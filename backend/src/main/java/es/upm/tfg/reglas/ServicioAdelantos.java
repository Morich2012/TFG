package es.upm.tfg.reglas;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.Movimiento;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Adelanto de paga (mecánica ADELANTO_PAGA, concepto «deuda»). El hijo pide parte de su próxima
 * paga; un adulto lo aprueba o lo rechaza; la paga siguiente llega rebajada en lo adelantado más la
 * comisión ({@link ServicioPagas}). Las reglas son las de un préstamo pequeño y honrado: como mucho
 * la mitad de la paga, uno a la vez y con el coste dicho antes de pedirlo.
 */
@Service
@Transactional
public class ServicioAdelantos {

    /** Comisión, en %, redondeada hacia arriba: pedir prestado siempre cuesta algo. */
    static final int COMISION_PORCENTAJE = 10;
    /** Lo más que se puede adelantar, en % de la paga. */
    static final int MAXIMO_PORCENTAJE = 50;
    static final String ORIGEN = "ADELANTO";

    private final JdbcClient jdbc;
    private final ServicioLibro libro;

    public ServicioAdelantos(JdbcClient jdbc, ServicioLibro libro) {
        this.jdbc = jdbc;
        this.libro = libro;
    }

    /** ceil(cantidad × 10 / 100). */
    static long comision(long cantidad) {
        return (cantidad * COMISION_PORCENTAJE + 99) / 100;
    }

    public AdelantoDto pedir(UsuarioActual u, long cantidad) {
        long paga = pagaActiva(u.miembroId());
        long maximo = paga * MAXIMO_PORCENTAJE / 100;
        if (maximo < 1) {
            throw ErrorApi.estadoInvalido("Con esta paga no se puede pedir un adelanto");
        }
        if (cantidad > maximo) {
            throw ErrorApi.datosInvalidos("Puedes pedir como mucho " + maximo + " bellotas: la mitad de tu paga");
        }
        boolean abierto = jdbc.sql("SELECT count(*) FROM adelanto_paga WHERE hijo_id = ? AND estado IN ('PEDIDO', 'APROBADO')")
                .param(u.miembroId()).query(Long.class).single() > 0;
        if (abierto) {
            throw ErrorApi.estadoInvalido("Ya tienes un adelanto sin devolver: espera a tu próxima paga");
        }
        long id = jdbc.sql("""
                INSERT INTO adelanto_paga (familia_id, hijo_id, cantidad, comision) VALUES (?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), cantidad, comision(cantidad)).query(Long.class).single();
        return obtener(u.familiaId(), id);
    }

    /** Un adulto ve los de todos; un hijo, solo los suyos. */
    @Transactional(readOnly = true)
    public List<AdelantoDto> listar(UsuarioActual u, String estado) {
        String sql = SELECT + " WHERE familia_id = :familia AND estado = :estado"
                + (u.esAdulto() ? "" : " AND hijo_id = :yo") + " ORDER BY creado_en, id";
        var consulta = jdbc.sql(sql).param("familia", u.familiaId()).param("estado", estado);
        if (!u.esAdulto()) {
            consulta = consulta.param("yo", u.miembroId());
        }
        return consulta.query(ServicioAdelantos::dto).list();
    }

    /** Aprobarlo mete las monedas en el monedero; la deuda se cobra sola en la próxima paga. */
    public AdelantoDto resolver(UsuarioActual u, long adelantoId, boolean aprobado) {
        Map<String, Object> a = jdbc.sql("""
                SELECT hijo_id, cantidad, estado FROM adelanto_paga WHERE id = ? AND familia_id = ? FOR UPDATE""")
                .params(adelantoId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (!"PEDIDO".equals(a.get("estado"))) {
            throw ErrorApi.estadoInvalido("Este adelanto ya está resuelto");
        }
        long hijo = ((Number) a.get("hijo_id")).longValue();
        long cantidad = ((Number) a.get("cantidad")).longValue();
        if (!aprobado) {
            jdbc.sql("UPDATE adelanto_paga SET estado = 'RECHAZADO', resuelto_por = ?, resuelto_en = now() WHERE id = ?")
                    .params(u.miembroId(), adelantoId).update();
            return obtener(u.familiaId(), adelantoId);
        }
        // Si entretanto le han quitado o bajado la paga, ya no se puede devolver.
        if (cantidad > pagaActiva(hijo) * MAXIMO_PORCENTAJE / 100) {
            throw ErrorApi.estadoInvalido("Su paga ya no da para este adelanto");
        }
        long monedero = libro.monedero(u.familiaId(), hijo).orElseThrow(ErrorApi::noEncontrado);
        Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), libro.banco(u.familiaId()), monedero, cantidad,
                TipoMovimiento.ADELANTO_PAGA, "Adelanto de la paga", u.miembroId()).originadoPor(ORIGEN, adelantoId));
        jdbc.sql("""
                UPDATE adelanto_paga SET estado = 'APROBADO', resuelto_por = ?, resuelto_en = now(), movimiento_id = ?
                 WHERE id = ?""").params(u.miembroId(), m.getId(), adelantoId).update();
        return obtener(u.familiaId(), adelantoId);
    }

    private long pagaActiva(long hijoId) {
        return jdbc.sql("SELECT cantidad FROM regla_paga WHERE hijo_id = ? AND activa").param(hijoId)
                .query(Long.class).optional()
                .orElseThrow(() -> ErrorApi.estadoInvalido("Sin paga no hay adelanto: pide a tus padres que te pongan una"));
    }

    private AdelantoDto obtener(long familiaId, long id) {
        return jdbc.sql(SELECT + " WHERE familia_id = ? AND id = ?").params(familiaId, id)
                .query(ServicioAdelantos::dto).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT = """
            SELECT id, hijo_id, cantidad, comision, estado, creado_en, resuelto_en, devuelto_en FROM adelanto_paga
            """;

    private static AdelantoDto dto(ResultSet rs, int fila) throws SQLException {
        long cantidad = rs.getLong("cantidad");
        long comision = rs.getLong("comision");
        return new AdelantoDto(rs.getLong("id"), rs.getLong("hijo_id"), cantidad, comision, cantidad + comision,
                rs.getString("estado"), rs.getObject("creado_en", OffsetDateTime.class),
                rs.getObject("resuelto_en", OffsetDateTime.class), rs.getObject("devuelto_en", OffsetDateTime.class));
    }
}
