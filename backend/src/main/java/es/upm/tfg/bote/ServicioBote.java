package es.upm.tfg.bote;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.progreso.ServicioExperiencia;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;
import es.upm.tfg.tareas.TareaAprobada;

/**
 * El Estado familiar (mecánica ESTADO_FAMILIAR): de cada tarea pagada a un hijo con la mecánica
 * se retiene un porcentaje que va al bote común (movimiento IMPUESTO, en la misma transacción que
 * el pago). Todos ven quién aporta; un adulto decide cuándo y en qué se gasta (GASTO_COMUN).
 */
@Service
@Transactional
public class ServicioBote {

    /** Valor de movimiento.origen_tipo del impuesto (el origen es la asignación pagada). */
    static final String ORIGEN_IMPUESTO = "ASIGNACION";
    static final String ORIGEN_GASTO = "BOTE";

    private final JdbcClient jdbc;
    private final ServicioLibro libro;
    private final ServicioMecanicas mecanicas;
    private final ServicioExperiencia experiencia;

    public ServicioBote(JdbcClient jdbc, ServicioLibro libro, ServicioMecanicas mecanicas,
            ServicioExperiencia experiencia) {
        this.jdbc = jdbc;
        this.libro = libro;
        this.mecanicas = mecanicas;
        this.experiencia = experiencia;
    }

    private record Config(long cuentaId, String nombre, int porcentaje, Long meta) {
    }

    private Optional<Config> config(long familiaId, boolean bloquear) {
        return jdbc.sql("SELECT cuenta_id, nombre, porcentaje, meta FROM bote_comun WHERE familia_id = ?"
                + (bloquear ? " FOR UPDATE" : ""))
                .param(familiaId)
                .query((rs, i) -> new Config(rs.getLong(1), rs.getString(2), rs.getInt(3), (Long) rs.getObject(4)))
                .optional();
    }

    @Transactional(readOnly = true)
    public BoteDto obtener(UsuarioActual u) {
        return dto(u.familiaId());
    }

    /** Crea el bote la primera vez (con su cuenta) o cambia nombre, porcentaje y meta. */
    public BoteDto configurar(UsuarioActual u, BotePeticion p) {
        Optional<Config> actual = config(u.familiaId(), true);
        String nombre = p.nombre().strip();
        if (actual.isEmpty()) {
            long cuenta = jdbc.sql("INSERT INTO cuenta (familia_id, tipo, nombre) VALUES (?, 'BOTE', ?) RETURNING id")
                    .params(u.familiaId(), "Caja de impuestos").query(Long.class).single();
            jdbc.sql("INSERT INTO bote_comun (familia_id, cuenta_id, nombre, porcentaje, meta) VALUES (?, ?, ?, ?, ?)")
                    .params(u.familiaId(), cuenta, nombre, p.porcentaje(), p.meta()).update();
        } else {
            jdbc.sql("""
                    UPDATE bote_comun SET nombre = ?, porcentaje = ?, meta = ?, actualizado_en = now()
                     WHERE familia_id = ?""")
                    .params(nombre, p.porcentaje(), p.meta(), u.familiaId()).update();
        }
        return dto(u.familiaId());
    }

    /**
     * Gasta parte del bote (al banco de la familia: lo que se compre se paga fuera de la app). Los
     * hijos que aportaron reciben el logro «Lo que es de todos». Sin saldo, SALDO_INSUFICIENTE (lo
     * comprueba el libro).
     */
    public BoteDto gastar(UsuarioActual u, GastoBotePeticion p, String clave) {
        if (libro.porClave(u.familiaId(), clave).isPresent()) {
            return dto(u.familiaId());
        }
        Config c = config(u.familiaId(), true)
                .orElseThrow(() -> ErrorApi.estadoInvalido("La familia aún no tiene caja de impuestos"));
        libro.registrar(NuevoMovimiento.de(u.familiaId(), c.cuentaId(), libro.banco(u.familiaId()), p.importe(),
                TipoMovimiento.GASTO_COMUN, p.concepto().strip(), u.miembroId())
                .originadoPor(ORIGEN_GASTO, u.familiaId()).conClave(clave));
        for (BoteDto.Aportacion a : aportaciones(u.familiaId(), c.cuentaId())) {
            experiencia.conceder(u.familiaId(), a.miembroId(), "BIEN_COMUN");
        }
        return dto(u.familiaId());
    }

    /** Retiene el impuesto de una tarea recién pagada (si el hijo tiene la mecánica y hay porcentaje). */
    @EventListener
    public void tareaAprobada(TareaAprobada e) {
        Optional<Config> c = config(e.familiaId(), false);
        if (c.isEmpty() || c.get().porcentaje() == 0 || !mecanicas.activa(e.hijoId(), "ESTADO_FAMILIAR")) {
            return;
        }
        long impuesto = impuesto(e.recompensa(), c.get().porcentaje());
        if (impuesto == 0) {
            return;
        }
        long monedero = libro.monedero(e.familiaId(), e.hijoId()).orElseThrow();
        String concepto = jdbc.sql("""
                SELECT t.titulo FROM asignacion_tarea a JOIN tarea t ON t.id = a.tarea_id WHERE a.id = ?""")
                .param(e.asignacionId()).query(String.class).single();
        libro.registrar(NuevoMovimiento.de(e.familiaId(), monedero, c.get().cuentaId(), impuesto,
                TipoMovimiento.IMPUESTO, "Impuesto: " + concepto, null)
                .originadoPor(ORIGEN_IMPUESTO, e.asignacionId()));
    }

    /** Hacia abajo, como en la nómina: con un 10 %, una tarea de 5 no paga nada y una de 10, 1. */
    static long impuesto(long pago, int porcentaje) {
        return pago * porcentaje / 100;
    }

    private BoteDto dto(long familiaId) {
        Optional<Config> c = config(familiaId, false);
        if (c.isEmpty()) {
            return new BoteDto(false, null, 0, null, 0, 0, List.of(), List.of());
        }
        long cuenta = c.get().cuentaId();
        long saldo = jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
        List<BoteDto.Aportacion> aportaciones = aportaciones(familiaId, cuenta);
        List<BoteDto.Gasto> gastos = jdbc.sql("""
                SELECT id, concepto, cantidad, creado_en FROM movimiento
                 WHERE cuenta_origen_id = ? AND tipo = 'GASTO_COMUN' ORDER BY id DESC LIMIT 10""")
                .param(cuenta).query(ServicioBote::gasto).list();
        long total = aportaciones.stream().mapToLong(BoteDto.Aportacion::total).sum();
        return new BoteDto(true, c.get().nombre(), c.get().porcentaje(), c.get().meta(), saldo, total, aportaciones,
                gastos);
    }

    private List<BoteDto.Aportacion> aportaciones(long familiaId, long cuenta) {
        return jdbc.sql("""
                SELECT m.id, m.nombre, sum(mv.cantidad) AS total
                  FROM movimiento mv JOIN cuenta c ON c.id = mv.cuenta_origen_id JOIN miembro m ON m.id = c.titular_id
                 WHERE mv.cuenta_destino_id = ? AND mv.tipo = 'IMPUESTO' AND mv.familia_id = ?
                 GROUP BY m.id, m.nombre ORDER BY total DESC, m.id""")
                .params(cuenta, familiaId)
                .query((rs, i) -> new BoteDto.Aportacion(rs.getLong(1), rs.getString(2), rs.getLong(3))).list();
    }

    private static BoteDto.Gasto gasto(ResultSet rs, int fila) throws SQLException {
        return new BoteDto.Gasto(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getObject(4, OffsetDateTime.class));
    }
}
