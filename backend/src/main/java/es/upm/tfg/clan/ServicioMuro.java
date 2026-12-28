package es.upm.tfg.clan;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.MiembroDadoDeBaja;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * El muro del Clan (RF-46, RF-47): mensajes de hasta 140 caracteres de cualquier miembro, reacciones
 * con cuatro emojis fijos y avisos automáticos (logros, aportaciones y la megahucha llena). Un adulto
 * puede borrar cualquier mensaje; cada uno, los suyos. Como hay texto libre de menores, todo se
 * borra a los 90 días y con la baja del miembro (y con la familia, en cascada).
 */
@Service
public class ServicioMuro {

    static final int LARGO_MAXIMO = 140;
    static final Period CONSERVACION = Period.ofDays(90);
    private static final int MAXIMO_LISTA = 100;
    private static final Logger log = LoggerFactory.getLogger(ServicioMuro.class);
    private static final String COLUMNAS = """
            SELECT mm.id, mm.tipo, mm.autor_id, a.nombre AS autor_nombre, a.avatar AS autor_avatar, mm.texto,
                   mm.logro_codigo, l.nombre AS logro_nombre, mm.cantidad, mm.creado_en
              FROM mensaje_muro mm
              JOIN miembro a ON a.id = mm.autor_id
              LEFT JOIN logro l ON l.codigo = mm.logro_codigo
            """;

    private final JdbcClient jdbc;
    private final Clock reloj;

    public ServicioMuro(JdbcClient jdbc, Clock reloj) {
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    private record Fila(long id, String tipo, long autorId, String autorNombre, String autorAvatar, String texto,
            String logroCodigo, String logroNombre, Long cantidad, OffsetDateTime creadoEn) {
    }

    /**
     * Lo de los últimos 90 días, de lo más nuevo a lo más antiguo, con las reacciones. Se ordena por id
     * y no por la hora: el aviso de un logro lo escribe un disparador con la hora de la transacción.
     */
    @Transactional(readOnly = true)
    public List<MensajeMuroDto> listar(UsuarioActual u) {
        List<Fila> filas = jdbc.sql(COLUMNAS + """
                 WHERE mm.familia_id = ? AND mm.creado_en > ?
                 ORDER BY mm.id DESC
                 LIMIT ?""")
                .params(u.familiaId(), OffsetDateTime.now(reloj).minus(CONSERVACION), MAXIMO_LISTA)
                .query(ServicioMuro::fila).list();
        Map<Long, Map<String, Integer>> cuentas = new HashMap<>();
        Map<Long, String> mias = new HashMap<>();
        jdbc.sql("""
                SELECT r.mensaje_id, r.emoji, r.miembro_id FROM reaccion_muro r
                  JOIN mensaje_muro mm ON mm.id = r.mensaje_id
                 WHERE mm.familia_id = ? AND mm.creado_en > ?""")
                .params(u.familiaId(), OffsetDateTime.now(reloj).minus(CONSERVACION))
                .query((rs, i) -> {
                    long mensaje = rs.getLong(1);
                    cuentas.computeIfAbsent(mensaje, k -> new LinkedHashMap<>()).merge(rs.getString(2), 1, Integer::sum);
                    if (rs.getLong(3) == u.miembroId()) {
                        mias.put(mensaje, rs.getString(2));
                    }
                    return null;
                }).list();
        return filas.stream().map(f -> dto(u, f, cuentas.getOrDefault(f.id(), Map.of()), mias.get(f.id()))).toList();
    }

    @Transactional
    public MensajeMuroDto escribir(UsuarioActual u, String texto) {
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.isEmpty() || limpio.length() > LARGO_MAXIMO) {
            throw ErrorApi.datosInvalidos("El mensaje tiene que tener entre 1 y " + LARGO_MAXIMO + " caracteres");
        }
        long id = jdbc.sql("""
                INSERT INTO mensaje_muro (familia_id, autor_id, tipo, texto, creado_en)
                VALUES (?, ?, 'MENSAJE', ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), limpio, OffsetDateTime.now(reloj))
                .query(Long.class).single();
        return uno(u, id);
    }

    /** Un adulto borra cualquiera; los demás, solo sus mensajes (los avisos, solo un adulto). */
    @Transactional
    public void borrar(UsuarioActual u, long mensajeId) {
        Fila f = fila(u.familiaId(), mensajeId);
        if (!puedeBorrar(u, f)) {
            throw ErrorApi.prohibido("Solo un adulto o quien lo escribió puede borrar este mensaje");
        }
        jdbc.sql("DELETE FROM mensaje_muro WHERE id = ? AND familia_id = ?").params(mensajeId, u.familiaId()).update();
    }

    /** Pone (o cambia) la reacción del miembro a un mensaje. Solo la suya: otro miembroId da 404. */
    @Transactional
    public MensajeMuroDto reaccionar(UsuarioActual u, long mensajeId, long miembroId, String emoji) {
        if (miembroId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        fila(u.familiaId(), mensajeId);
        jdbc.sql("""
                INSERT INTO reaccion_muro (mensaje_id, miembro_id, emoji, creada_en) VALUES (?, ?, ?, ?)
                ON CONFLICT (mensaje_id, miembro_id) DO UPDATE SET emoji = EXCLUDED.emoji, creada_en = EXCLUDED.creada_en""")
                .params(mensajeId, miembroId, emoji, OffsetDateTime.now(reloj)).update();
        return uno(u, mensajeId);
    }

    @Transactional
    public MensajeMuroDto quitarReaccion(UsuarioActual u, long mensajeId, long miembroId) {
        if (miembroId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        fila(u.familiaId(), mensajeId);
        jdbc.sql("DELETE FROM reaccion_muro WHERE mensaje_id = ? AND miembro_id = ?").params(mensajeId, miembroId)
                .update();
        return uno(u, mensajeId);
    }

    /** Aviso automático (aportación a la megahucha, megahucha llena); lo llama el servicio de la megahucha. */
    @Transactional
    public void avisar(long familiaId, long autorId, String tipo, Long cantidad) {
        jdbc.sql("""
                INSERT INTO mensaje_muro (familia_id, autor_id, tipo, cantidad, creado_en) VALUES (?, ?, ?, ?, ?)""")
                .params(familiaId, autorId, tipo, cantidad, OffsetDateTime.now(reloj)).update();
    }

    /** Con la baja de un miembro se borra lo que escribió y sus reacciones. */
    @EventListener
    public void alDarDeBaja(MiembroDadoDeBaja evento) {
        jdbc.sql("DELETE FROM reaccion_muro WHERE miembro_id = ?").param(evento.miembroId()).update();
        jdbc.sql("DELETE FROM mensaje_muro WHERE familia_id = ? AND autor_id = ?")
                .params(evento.familiaId(), evento.miembroId()).update();
    }

    /** Cada día, a las 3:50, se borra lo de hace más de 90 días. */
    @Scheduled(cron = "${app.muro.cron:0 50 3 * * *}", zone = "Europe/Madrid")
    @Transactional
    public int borrarAntiguos() {
        int borrados = jdbc.sql("DELETE FROM mensaje_muro WHERE creado_en <= ?")
                .param(OffsetDateTime.now(reloj).minus(CONSERVACION)).update();
        if (borrados > 0) {
            log.info("Borrados {} mensajes del muro de hace más de 90 días", borrados);
        }
        return borrados;
    }

    private static boolean puedeBorrar(UsuarioActual u, Fila f) {
        return u.esAdulto() || ("MENSAJE".equals(f.tipo()) && f.autorId() == u.miembroId());
    }

    private MensajeMuroDto uno(UsuarioActual u, long id) {
        return listar(u).stream().filter(m -> m.id() == id).findFirst().orElseThrow(ErrorApi::noEncontrado);
    }

    private Fila fila(long familiaId, long id) {
        return jdbc.sql(COLUMNAS + "WHERE mm.id = ? AND mm.familia_id = ?").params(id, familiaId)
                .query(ServicioMuro::fila).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static MensajeMuroDto dto(UsuarioActual u, Fila f, Map<String, Integer> reacciones, String mia) {
        return new MensajeMuroDto(f.id(), f.tipo(), f.autorId(), f.autorNombre(), f.autorAvatar(), f.texto(),
                f.logroCodigo(), f.logroNombre(), f.cantidad(), f.creadoEn(), reacciones, mia, puedeBorrar(u, f));
    }

    private static Fila fila(ResultSet rs, int n) throws SQLException {
        return new Fila(rs.getLong("id"), rs.getString("tipo"), rs.getLong("autor_id"), rs.getString("autor_nombre"),
                rs.getString("autor_avatar"), rs.getString("texto"), rs.getString("logro_codigo"),
                rs.getString("logro_nombre"), (Long) rs.getObject("cantidad"),
                rs.getObject("creado_en", OffsetDateTime.class));
    }
}
