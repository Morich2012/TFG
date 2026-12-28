package es.upm.tfg.felicitaciones;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.MiembroDadoDeBaja;
import es.upm.tfg.familia.Rol;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Felicitaciones de los adultos a un hijo por lo que ha conseguido: una frase hecha de la app o un
 * texto propio de hasta 140 caracteres, con el motivo si se sabe (V24). Elogiar el esfuerzo en persona refuerza el hábito más que
 * los puntos; la app solo lo facilita. El hijo las lee, pero no responde: así no se guarda texto
 * libre del menor (privacidad). Se borran al año, con la baja del hijo y con la familia.
 */
@Service
public class ServicioFelicitaciones {

    static final int LARGO_MAXIMO = 140;
    /** Cuánto se guardan: un curso, más o menos. */
    static final Period CONSERVACION = Period.ofYears(1);
    private static final int MAXIMO_LISTA = 100;
    private static final Logger log = LoggerFactory.getLogger(ServicioFelicitaciones.class);
    private static final String COLUMNAS = """
            SELECT f.id, f.hijo_id, f.autor_id, a.nombre AS autor_nombre, f.texto, f.motivo, f.creada_en, f.leida_en
              FROM felicitacion f JOIN miembro a ON a.id = f.autor_id
            """;

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final Clock reloj;

    public ServicioFelicitaciones(JdbcClient jdbc, ServicioFamilia familia, Clock reloj) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.reloj = reloj;
    }

    @Transactional
    public FelicitacionDto felicitar(UsuarioActual u, long hijoId, String texto, String motivo) {
        Miembro hijo = familia.miembroDeLaFamilia(u, hijoId);
        if (hijo.getRol() != Rol.HIJO) {
            throw ErrorApi.datosInvalidos("Las felicitaciones son para los hijos");
        }
        String limpio = texto.strip();
        if (limpio.isEmpty() || limpio.length() > LARGO_MAXIMO) {
            throw ErrorApi.datosInvalidos("La felicitación tiene que tener entre 1 y " + LARGO_MAXIMO + " caracteres");
        }
        String porQue = motivo == null || motivo.isBlank() ? null : motivo.strip();
        if (porQue != null && porQue.length() > LARGO_MAXIMO) {
            throw ErrorApi.datosInvalidos("El motivo puede tener como mucho " + LARGO_MAXIMO + " caracteres");
        }
        long id = jdbc.sql("""
                INSERT INTO felicitacion (familia_id, hijo_id, autor_id, texto, motivo, creada_en)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), hijoId, u.miembroId(), limpio, porQue, OffsetDateTime.now(reloj))
                .query(Long.class).single();
        return una(u.familiaId(), id);
    }

    /** Las del último año, de la más nueva a la más antigua. Un hijo solo ve las suyas (404 si no). */
    @Transactional(readOnly = true)
    public List<FelicitacionDto> listar(UsuarioActual u, long hijoId, boolean sinLeer) {
        if (!u.esAdulto() && u.miembroId() != hijoId) {
            throw ErrorApi.noEncontrado();
        }
        familia.miembroDeLaFamilia(u, hijoId);
        return jdbc.sql(COLUMNAS + """
                 WHERE f.familia_id = ? AND f.hijo_id = ? AND f.creada_en > ?
                   AND (NOT ? OR f.leida_en IS NULL)
                 ORDER BY f.creada_en DESC, f.id DESC
                 LIMIT ?""")
                .params(u.familiaId(), hijoId, OffsetDateTime.now(reloj).minus(CONSERVACION), sinLeer, MAXIMO_LISTA)
                .query(ServicioFelicitaciones::fila).list();
    }

    /** El hijo la marca como leída; repetirlo conserva la primera fecha. */
    @Transactional
    public FelicitacionDto leer(UsuarioActual u, long felicitacionId) {
        int filas = jdbc.sql("""
                UPDATE felicitacion SET leida_en = coalesce(leida_en, ?)
                 WHERE id = ? AND familia_id = ? AND hijo_id = ?""")
                .params(OffsetDateTime.now(reloj), felicitacionId, u.familiaId(), u.miembroId())
                .update();
        if (filas == 0) {
            throw ErrorApi.noEncontrado();
        }
        return una(u.familiaId(), felicitacionId);
    }

    /** Con la baja de un hijo se borran sus felicitaciones (las que escribió un adulto dado de baja se quedan). */
    @EventListener
    public void alDarDeBaja(MiembroDadoDeBaja evento) {
        jdbc.sql("DELETE FROM felicitacion WHERE familia_id = ? AND hijo_id = ?")
                .params(evento.familiaId(), evento.miembroId()).update();
    }

    /** Cada día, a las 3:40, se borran las de hace más de un año. */
    @Scheduled(cron = "${app.felicitaciones.cron:0 40 3 * * *}", zone = "Europe/Madrid")
    @Transactional
    public int borrarAntiguas() {
        int borradas = jdbc.sql("DELETE FROM felicitacion WHERE creada_en <= ?")
                .param(OffsetDateTime.now(reloj).minus(CONSERVACION)).update();
        if (borradas > 0) {
            log.info("Borradas {} felicitaciones de hace más de un año", borradas);
        }
        return borradas;
    }

    private FelicitacionDto una(long familiaId, long id) {
        return jdbc.sql(COLUMNAS + "WHERE f.id = ? AND f.familia_id = ?").params(id, familiaId)
                .query(ServicioFelicitaciones::fila).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static FelicitacionDto fila(ResultSet rs, int n) throws SQLException {
        return new FelicitacionDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getLong("autor_id"),
                rs.getString("autor_nombre"), rs.getString("texto"), rs.getString("motivo"),
                rs.getObject("creada_en", OffsetDateTime.class), rs.getObject("leida_en", OffsetDateTime.class));
    }
}
