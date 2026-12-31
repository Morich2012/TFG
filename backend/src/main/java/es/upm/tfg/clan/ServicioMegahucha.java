package es.upm.tfg.clan;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.progreso.ServicioExperiencia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * La megahucha del Clan (RF-48): una meta común de la familia. Un adulto la crea; cada hijo aporta
 * desde su monedero (APORTACION_COMUN) y sale un aviso en el muro. Al llenarse, todos los que
 * aportaron ganan «En equipo» y el muro lo celebra; un adulto la usa (USO_COMUN, al banco: lo que se
 * compre se paga fuera de la app) y la familia puede empezar otra. Lo que pasa de la meta se queda
 * (no se devuelve): la meta es un mínimo.
 */
@Service
@Transactional
public class ServicioMegahucha {

    static final String ORIGEN = "MEGAHUCHA";
    static final String LOGRO = "EN_EQUIPO";

    private final JdbcClient jdbc;
    private final ServicioLibro libro;
    private final ServicioExperiencia experiencia;
    private final ServicioMuro muro;
    private final Clock reloj;

    public ServicioMegahucha(JdbcClient jdbc, ServicioLibro libro, ServicioExperiencia experiencia, ServicioMuro muro,
            Clock reloj) {
        this.jdbc = jdbc;
        this.libro = libro;
        this.experiencia = experiencia;
        this.muro = muro;
        this.reloj = reloj;
    }

    private record Config(long cuentaId, String nombre, long meta, OffsetDateTime llenaEn) {
    }

    private Optional<Config> config(long familiaId, boolean bloquear) {
        return jdbc.sql("SELECT cuenta_id, nombre, meta, llena_en FROM megahucha WHERE familia_id = ?"
                + (bloquear ? " FOR UPDATE" : ""))
                .param(familiaId)
                .query((rs, i) -> new Config(rs.getLong(1), rs.getString(2), rs.getLong(3),
                        rs.getObject(4, OffsetDateTime.class)))
                .optional();
    }

    @Transactional(readOnly = true)
    public MegahuchaDto obtener(UsuarioActual u) {
        return dto(u.familiaId());
    }

    /**
     * Crea la megahucha (con su cuenta) o cambia su nombre y meta. La meta no puede bajar de lo que
     * ya hay dentro si aún no se ha llenado (se llenaría sola sin que nadie aporte).
     */
    public MegahuchaDto configurar(UsuarioActual u, MegahuchaPeticion p) {
        Optional<Config> actual = config(u.familiaId(), true);
        String nombre = p.nombre().strip();
        if (actual.isEmpty()) {
            long cuenta = jdbc.sql("""
                    INSERT INTO cuenta (familia_id, tipo, nombre) VALUES (?, 'MEGAHUCHA', ?) RETURNING id""")
                    .params(u.familiaId(), "Megahucha").query(Long.class).single();
            jdbc.sql("""
                    INSERT INTO megahucha (familia_id, cuenta_id, nombre, meta, creada_por, creada_en)
                    VALUES (?, ?, ?, ?, ?, ?)""")
                    .params(u.familiaId(), cuenta, nombre, p.meta(), u.miembroId(), OffsetDateTime.now(reloj)).update();
        } else {
            Config c = actual.get();
            if (c.llenaEn() == null && p.meta() <= saldo(c.cuentaId())) {
                throw ErrorApi.datosInvalidos("La meta tiene que ser mayor que lo que ya hay dentro");
            }
            jdbc.sql("UPDATE megahucha SET nombre = ?, meta = ? WHERE familia_id = ?")
                    .params(nombre, p.meta(), u.familiaId()).update();
        }
        return dto(u.familiaId());
    }

    /**
     * Un hijo aporta desde su monedero (sin saldo, SALDO_INSUFICIENTE, lo comprueba el libro); un
     * adulto, desde el banco de la familia: son bellotas nuevas respaldadas por su dinero (V28).
     */
    public MegahuchaDto aportar(UsuarioActual u, long cantidad, String clave) {
        if (libro.porClave(u.familiaId(), clave).isPresent()) {
            return dto(u.familiaId());
        }
        Config c = config(u.familiaId(), true)
                .orElseThrow(() -> ErrorApi.estadoInvalido("La familia aún no tiene megahucha"));
        if (c.llenaEn() != null) {
            throw ErrorApi.estadoInvalido("La megahucha ya está llena: falta que un adulto la use");
        }
        long origen = u.esAdulto() ? libro.banco(u.familiaId())
                : libro.monedero(u.familiaId(), u.miembroId())
                        .orElseThrow(() -> ErrorApi.prohibido("Solo los hijos aportan desde su monedero"));
        TipoMovimiento tipo = u.esAdulto() ? TipoMovimiento.APORTACION_RESPALDADA : TipoMovimiento.APORTACION_COMUN;
        libro.registrar(NuevoMovimiento.de(u.familiaId(), origen, c.cuentaId(), cantidad,
                tipo, "Megahucha: " + c.nombre(), u.miembroId())
                .originadoPor(ORIGEN, u.familiaId()).conClave(clave));
        muro.avisar(u.familiaId(), u.miembroId(), "APORTACION", cantidad);
        if (saldo(c.cuentaId()) >= c.meta()) {
            jdbc.sql("UPDATE megahucha SET llena_en = ? WHERE familia_id = ?")
                    .params(OffsetDateTime.now(reloj), u.familiaId()).update();
            muro.avisar(u.familiaId(), u.miembroId(), "MEGAHUCHA_LLENA", null);
            for (MegahuchaDto.Aportacion a : aportaciones(u.familiaId(), c.cuentaId())) {
                if (!a.respaldada()) {
                    experiencia.conceder(u.familiaId(), a.miembroId(), LOGRO);
                }
            }
        }
        return dto(u.familiaId());
    }

    /**
     * Un adulto usa lo juntado (todo, al banco) y la megahucha se cierra para poder empezar otra.
     * Se puede usar antes de llenarla (p. ej. si la familia cambia de plan).
     */
    public MegahuchaDto usar(UsuarioActual u, String clave) {
        if (libro.porClave(u.familiaId(), clave).isPresent()) {
            return dto(u.familiaId());
        }
        Config c = config(u.familiaId(), true)
                .orElseThrow(() -> ErrorApi.estadoInvalido("La familia aún no tiene megahucha"));
        long saldo = saldo(c.cuentaId());
        if (saldo > 0) {
            libro.registrar(NuevoMovimiento.de(u.familiaId(), c.cuentaId(), libro.banco(u.familiaId()), saldo,
                    TipoMovimiento.USO_COMUN, c.nombre(), u.miembroId())
                    .originadoPor(ORIGEN, u.familiaId()).conClave(clave));
        }
        jdbc.sql("DELETE FROM megahucha WHERE familia_id = ?").param(u.familiaId()).update();
        jdbc.sql("UPDATE cuenta SET cerrada_en = ? WHERE id = ?").params(OffsetDateTime.now(reloj), c.cuentaId())
                .update();
        return dto(u.familiaId());
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }

    private MegahuchaDto dto(long familiaId) {
        Optional<Config> c = config(familiaId, false);
        if (c.isEmpty()) {
            return new MegahuchaDto(false, null, 0, 0, null, List.of());
        }
        return new MegahuchaDto(true, c.get().nombre(), c.get().meta(), saldo(c.get().cuentaId()), c.get().llenaEn(),
                aportaciones(familiaId, c.get().cuentaId()));
    }

    private List<MegahuchaDto.Aportacion> aportaciones(long familiaId, long cuenta) {
        return jdbc.sql("""
                SELECT m.id, m.nombre, sum(mv.cantidad) AS total, bool_or(mv.tipo = 'APORTACION_RESPALDADA')
                  FROM movimiento mv JOIN cuenta c ON c.id = mv.cuenta_origen_id
                  JOIN miembro m ON m.id = CASE WHEN mv.tipo = 'APORTACION_COMUN' THEN c.titular_id ELSE mv.autor_id END
                 WHERE mv.cuenta_destino_id = ? AND mv.tipo IN ('APORTACION_COMUN', 'APORTACION_RESPALDADA')
                   AND mv.familia_id = ?
                 GROUP BY m.id, m.nombre ORDER BY total DESC, m.id""")
                .params(cuenta, familiaId)
                .query((rs, i) -> new MegahuchaDto.Aportacion(rs.getLong(1), rs.getString(2), rs.getLong(3),
                        rs.getBoolean(4))).list();
    }
}
