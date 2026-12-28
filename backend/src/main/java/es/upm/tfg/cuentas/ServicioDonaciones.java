package es.upm.tfg.cuentas;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.seguridad.UsuarioActual;
import es.upm.tfg.tienda.TipoDeCambio;

/**
 * Hucha solidaria (mecánica HUCHA_SOLIDARIA). El hijo ahorra para una causa y, al donar, las monedas
 * salen de la hucha al banco de la familia (movimiento DONACION): ya no son suyas. Queda una donación
 * pendiente hasta que un adulto entrega los euros a la causa, y entonces puede poner lo mismo que el
 * hijo («la familia duplica»). Como en el canje por euros, la app no mueve dinero real.
 */
@Service
@Transactional
public class ServicioDonaciones {

    /** Valor de movimiento.origen_tipo en las donaciones. */
    static final String ORIGEN = "DONACION";

    private final ServicioHuchas huchas;
    private final ServicioLibro libro;
    private final TipoDeCambio cambio;
    private final ApplicationEventPublisher eventos;
    private final JdbcClient jdbc;

    public ServicioDonaciones(ServicioHuchas huchas, ServicioLibro libro, TipoDeCambio cambio,
            ApplicationEventPublisher eventos, JdbcClient jdbc) {
        this.huchas = huchas;
        this.libro = libro;
        this.cambio = cambio;
        this.eventos = eventos;
        this.jdbc = jdbc;
    }

    /** El hijo dona {@code cantidad} monedas de una hucha solidaria suya. */
    public DonacionDto donar(UsuarioActual u, long huchaId, long cantidad, String clave) {
        var repetido = libro.porClave(u.familiaId(), clave);
        if (repetido.isPresent()) {
            Movimiento m = repetido.get();
            if (!ORIGEN.equals(m.getOrigenTipo())) {
                throw ErrorApi.estadoInvalido("Esta operación ya se hizo con otros datos. Actualiza la pantalla y prueba otra vez");
            }
            return obtener(u.familiaId(), m.getOrigenId());
        }
        Cuenta h = huchas.paraSacar(u, huchaId);
        if (h.getCausa() == null) {
            throw ErrorApi.estadoInvalido("Solo se dona desde una hucha solidaria");
        }
        int mpe = cambio.monedasPorEuro(u.familiaId());
        if (!TipoDeCambio.centimosExactos(cantidad, mpe)) {
            throw ErrorApi.datosInvalidos("Con " + mpe + " bellotas por euro, " + cantidad
                    + " bellotas no dan céntimos exactos; prueba con " + TipoDeCambio.cantidadValidaCercana(cantidad, mpe));
        }
        long id = jdbc.sql("SELECT nextval(pg_get_serial_sequence('donacion', 'id'))").query(Long.class).single();
        Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), h.getId(), libro.banco(u.familiaId()), cantidad,
                TipoMovimiento.DONACION, "Donación: " + h.getCausa(), u.miembroId())
                .originadoPor(ORIGEN, id).conClave(clave));
        jdbc.sql("""
                INSERT INTO donacion (id, familia_id, hijo_id, hucha_id, causa, cantidad, importe_centimos, movimiento_id)
                OVERRIDING SYSTEM VALUE VALUES (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, u.familiaId(), u.miembroId(), h.getId(), h.getCausa(), cantidad,
                        TipoDeCambio.aCentimos(cantidad, mpe), m.getId())
                .update();
        eventos.publishEvent(new DonacionRealizada(u.familiaId(), u.miembroId(), id));
        return obtener(u.familiaId(), id);
    }

    /** Un adulto ve las de todos; un hijo, solo las suyas. */
    @Transactional(readOnly = true)
    public List<DonacionDto> listar(UsuarioActual u, String estado) {
        String sql = SELECT + " WHERE familia_id = :familia AND estado = :estado"
                + (u.esAdulto() ? "" : " AND hijo_id = :yo") + " ORDER BY creada_en, id";
        var consulta = jdbc.sql(sql).param("familia", u.familiaId()).param("estado", estado);
        if (!u.esAdulto()) {
            consulta = consulta.param("yo", u.miembroId());
        }
        return consulta.query(ServicioDonaciones::dto).list();
    }

    /**
     * El adulto ha entregado los euros a la causa. La familia puede añadir hasta lo mismo que el
     * hijo: duplicar es el máximo, para que el mérito siga siendo suyo.
     */
    public DonacionDto entregar(UsuarioActual u, long donacionId, long aportacionFamilia) {
        Map<String, Object> d = jdbc.sql("SELECT estado, importe_centimos FROM donacion WHERE id = ? AND familia_id = ? FOR UPDATE")
                .params(donacionId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (!"PENDIENTE".equals(d.get("estado"))) {
            throw ErrorApi.estadoInvalido("Esta donación ya está entregada");
        }
        long importe = ((Number) d.get("importe_centimos")).longValue();
        if (aportacionFamilia > importe) {
            throw ErrorApi.datosInvalidos("La familia puede poner como mucho lo mismo que el hijo");
        }
        jdbc.sql("""
                UPDATE donacion SET estado = 'ENTREGADA', aportacion_familia_centimos = ?, entregada_por = ?,
                       entregada_en = now() WHERE id = ?""")
                .params(aportacionFamilia, u.miembroId(), donacionId).update();
        return obtener(u.familiaId(), donacionId);
    }

    private DonacionDto obtener(long familiaId, long id) {
        return jdbc.sql(SELECT + " WHERE familia_id = ? AND id = ?").params(familiaId, id)
                .query(ServicioDonaciones::dto).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT = """
            SELECT id, hijo_id, hucha_id, causa, cantidad, importe_centimos, aportacion_familia_centimos, estado,
                   creada_en, entregada_en FROM donacion
            """;

    private static DonacionDto dto(ResultSet rs, int fila) throws SQLException {
        return new DonacionDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getLong("hucha_id"), rs.getString("causa"),
                rs.getLong("cantidad"), rs.getLong("importe_centimos"), (Long) rs.getObject("aportacion_familia_centimos"),
                rs.getString("estado"), rs.getObject("creada_en", OffsetDateTime.class),
                rs.getObject("entregada_en", OffsetDateTime.class));
    }
}
