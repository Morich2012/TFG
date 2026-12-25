package es.upm.tfg.servicios;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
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
 * Mis servicios (mecánica SERVICIOS, concepto «emprendimiento»). El hijo publica lo que ofrece y
 * su precio; un adulto lo contrata al precio publicado (aunque el hijo lo cambie después, se
 * respeta el acordado); el hijo avisa de que está hecho y el adulto lo paga o lo cancela.
 */
@Service
@Transactional
public class ServicioEmprendimiento {

    static final String ORIGEN = "SERVICIO";

    private final JdbcClient jdbc;
    private final ServicioLibro libro;
    private final ApplicationEventPublisher eventos;

    public ServicioEmprendimiento(JdbcClient jdbc, ServicioLibro libro, ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.libro = libro;
        this.eventos = eventos;
    }

    public ServicioDto crear(UsuarioActual u, ServicioPeticion p) {
        String descripcion = p.descripcion() == null || p.descripcion().isBlank() ? null : p.descripcion().strip();
        long id = jdbc.sql("""
                INSERT INTO servicio (familia_id, hijo_id, nombre, descripcion, precio) VALUES (?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), p.nombre().strip(), descripcion, p.precio())
                .query(Long.class).single();
        return obtenerServicio(u.familiaId(), id);
    }

    /** Los servicios en oferta: un adulto ve los de todos (o los de un hijo); un hijo, los suyos. */
    @Transactional(readOnly = true)
    public List<ServicioDto> listar(UsuarioActual u, Long hijoId) {
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        String sql = SELECT_SERVICIO + " WHERE s.familia_id = :familia AND s.retirado_en IS NULL"
                + (hijo == null ? "" : " AND s.hijo_id = :hijo") + " ORDER BY s.precio, s.id";
        var consulta = jdbc.sql(sql).param("familia", u.familiaId());
        if (hijo != null) {
            consulta = consulta.param("hijo", hijo);
        }
        return consulta.query(ServicioEmprendimiento::servicio).list();
    }

    /** El hijo lo retira de su oferta; lo que ya estaba contratado sigue su curso. */
    public void retirar(UsuarioActual u, long servicioId) {
        int filas = jdbc.sql("""
                UPDATE servicio SET retirado_en = now()
                 WHERE id = ? AND familia_id = ? AND hijo_id = ? AND retirado_en IS NULL""")
                .params(servicioId, u.familiaId(), u.miembroId()).update();
        if (filas == 0) {
            throw ErrorApi.noEncontrado();
        }
    }

    public ContratoDto contratar(UsuarioActual u, long servicioId) {
        Map<String, Object> s = jdbc.sql("""
                SELECT hijo_id, precio, retirado_en FROM servicio WHERE id = ? AND familia_id = ? FOR UPDATE""")
                .params(servicioId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (s.get("retirado_en") != null) {
            throw ErrorApi.estadoInvalido("Ese servicio ya no se ofrece");
        }
        long id = jdbc.sql("""
                INSERT INTO contrato_servicio (familia_id, servicio_id, hijo_id, precio, contratado_por)
                VALUES (?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), servicioId, s.get("hijo_id"), s.get("precio"), u.miembroId())
                .query(Long.class).single();
        return obtenerContrato(u.familiaId(), id);
    }

    @Transactional(readOnly = true)
    public List<ContratoDto> listarContratos(UsuarioActual u, String estado, Long hijoId) {
        StringBuilder sql = new StringBuilder(SELECT_CONTRATO).append(" WHERE c.familia_id = :familia");
        Map<String, Object> p = new HashMap<>();
        p.put("familia", u.familiaId());
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        if (hijo != null) {
            sql.append(" AND c.hijo_id = :hijo");
            p.put("hijo", hijo);
        }
        if (estado != null) {
            sql.append(" AND c.estado = :estado");
            p.put("estado", estado);
        } else {
            sql.append(" AND c.estado IN ('CONTRATADO', 'HECHO')");
        }
        sql.append(" ORDER BY c.contratado_en, c.id");
        return jdbc.sql(sql.toString()).params(p).query(ServicioEmprendimiento::contrato).list();
    }

    /** HECHO lo dice el hijo; PAGADO (solo si está hecho) y CANCELADO, un adulto. */
    public ContratoDto cambiarEstado(UsuarioActual u, long contratoId, String estado) {
        Map<String, Object> c = jdbc.sql("""
                SELECT c.hijo_id, c.precio, c.estado, s.nombre FROM contrato_servicio c JOIN servicio s ON s.id = c.servicio_id
                 WHERE c.id = ? AND c.familia_id = ? FOR UPDATE OF c""")
                .params(contratoId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        long hijo = ((Number) c.get("hijo_id")).longValue();
        String actual = (String) c.get("estado");
        if (!u.esAdulto() && hijo != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        switch (estado) {
            case "HECHO" -> {
                if (u.esAdulto()) {
                    throw ErrorApi.prohibido("Es el hijo quien dice que lo ha hecho");
                }
                exigir(actual, "CONTRATADO", "Ya lo habías marcado como hecho");
                jdbc.sql("UPDATE contrato_servicio SET estado = 'HECHO', hecho_en = now() WHERE id = ?")
                        .param(contratoId).update();
            }
            case "PAGADO" -> {
                soloAdulto(u);
                exigir(actual, "HECHO", "Solo se paga cuando el servicio está hecho");
                long precio = ((Number) c.get("precio")).longValue();
                long monedero = libro.monedero(u.familiaId(), hijo)
                        .orElseThrow(() -> ErrorApi.estadoInvalido("El hijo ya no está en la familia"));
                Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), libro.banco(u.familiaId()), monedero,
                        precio, TipoMovimiento.SERVICIO, "Servicio: " + c.get("nombre"), u.miembroId())
                        .originadoPor(ORIGEN, contratoId));
                jdbc.sql("""
                        UPDATE contrato_servicio SET estado = 'PAGADO', resuelto_por = ?, resuelto_en = now(), movimiento_id = ?
                         WHERE id = ?""").params(u.miembroId(), m.getId(), contratoId).update();
                eventos.publishEvent(new ServicioPagado(u.familiaId(), hijo, contratoId, precio));
            }
            default -> {
                soloAdulto(u);
                if (!"CONTRATADO".equals(actual) && !"HECHO".equals(actual)) {
                    throw ErrorApi.estadoInvalido("Este contrato ya está " + actual.toLowerCase());
                }
                jdbc.sql("UPDATE contrato_servicio SET estado = 'CANCELADO', resuelto_por = ?, resuelto_en = now() WHERE id = ?")
                        .params(u.miembroId(), contratoId).update();
            }
        }
        return obtenerContrato(u.familiaId(), contratoId);
    }

    private static void soloAdulto(UsuarioActual u) {
        if (!u.esAdulto()) {
            throw ErrorApi.prohibido("Solo un adulto puede pagar o cancelar un servicio");
        }
    }

    private static void exigir(String actual, String esperado, String mensaje) {
        if (!esperado.equals(actual)) {
            throw ErrorApi.estadoInvalido(mensaje);
        }
    }

    private ServicioDto obtenerServicio(long familiaId, long id) {
        return jdbc.sql(SELECT_SERVICIO + " WHERE s.familia_id = ? AND s.id = ?").params(familiaId, id)
                .query(ServicioEmprendimiento::servicio).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private ContratoDto obtenerContrato(long familiaId, long id) {
        return jdbc.sql(SELECT_CONTRATO + " WHERE c.familia_id = ? AND c.id = ?").params(familiaId, id)
                .query(ServicioEmprendimiento::contrato).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT_SERVICIO = """
            SELECT s.id, s.hijo_id, s.nombre, s.descripcion, s.precio, s.creado_en,
                   (SELECT count(*) FROM contrato_servicio c WHERE c.servicio_id = s.id AND c.estado = 'PAGADO') AS pagados
              FROM servicio s
            """;

    private static final String SELECT_CONTRATO = """
            SELECT c.id, c.servicio_id, s.nombre, c.hijo_id, c.precio, c.estado, c.contratado_en, c.hecho_en, c.resuelto_en
              FROM contrato_servicio c
              JOIN servicio s ON s.id = c.servicio_id
            """;

    private static ServicioDto servicio(ResultSet rs, int fila) throws SQLException {
        return new ServicioDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getString("nombre"),
                rs.getString("descripcion"), rs.getLong("precio"), rs.getObject("creado_en", OffsetDateTime.class),
                rs.getInt("pagados"));
    }

    private static ContratoDto contrato(ResultSet rs, int fila) throws SQLException {
        return new ContratoDto(rs.getLong("id"), rs.getLong("servicio_id"), rs.getString("nombre"),
                rs.getLong("hijo_id"), rs.getLong("precio"), rs.getString("estado"),
                rs.getObject("contratado_en", OffsetDateTime.class), rs.getObject("hecho_en", OffsetDateTime.class),
                rs.getObject("resuelto_en", OffsetDateTime.class));
    }
}
