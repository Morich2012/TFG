package es.upm.tfg.tienda;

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
 * Dinero real (RF-36). La app no mueve euros: el hijo canjea monedas, que vuelven al banco de la
 * familia, y queda apuntado «Debes 5,00 € a Lucía» hasta que un adulto lo da en mano y lo marca.
 * Así se ve que las monedas valen algo fuera de la app y que canjearlas es gastarlas.
 */
@Service
@Transactional
public class ServicioPagos {

    /** Valor de movimiento.origen_tipo en los canjes. */
    static final String ORIGEN = "PAGO_PENDIENTE";

    private final ServicioLibro libro;
    private final TipoDeCambio cambio;
    private final JdbcClient jdbc;

    public ServicioPagos(ServicioLibro libro, TipoDeCambio cambio, JdbcClient jdbc) {
        this.libro = libro;
        this.cambio = cambio;
        this.jdbc = jdbc;
    }

    /** El hijo canjea monedas por euros. Solo cantidades que salgan en céntimos exactos. */
    public PagoPendienteDto canjear(UsuarioActual u, long cantidad, String clave) {
        var repetido = libro.porClave(u.familiaId(), clave);
        if (repetido.isPresent()) {
            Movimiento m = repetido.get();
            if (!ORIGEN.equals(m.getOrigenTipo())) {
                throw ErrorApi.estadoInvalido("Esta operación ya se hizo con otros datos. Actualiza la pantalla y prueba otra vez");
            }
            return obtener(u.familiaId(), m.getOrigenId());
        }
        int mpe = cambio.monedasPorEuro(u.familiaId());
        if (!TipoDeCambio.centimosExactos(cantidad, mpe)) {
            throw ErrorApi.datosInvalidos("Con " + mpe + " bellotas por euro, " + cantidad
                    + " bellotas no dan céntimos exactos; prueba con " + TipoDeCambio.cantidadValidaCercana(cantidad, mpe));
        }
        long centimos = TipoDeCambio.aCentimos(cantidad, mpe);
        long monedero = libro.monedero(u.familiaId(), u.miembroId()).orElseThrow(ErrorApi::noEncontrado);
        Long categoria = jdbc.sql("SELECT id FROM categoria WHERE codigo = 'DINERO_REAL'")
                .query(Long.class).optional().orElse(null);
        long pagoId = jdbc.sql("SELECT nextval(pg_get_serial_sequence('pago_pendiente', 'id'))")
                .query(Long.class).single();
        Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), monedero, libro.banco(u.familiaId()), cantidad,
                TipoMovimiento.CANJE_EUROS, "Canje por " + TipoDeCambio.aEuros(cantidad, mpe).toPlainString() + " €",
                u.miembroId()).conCategoria(categoria).originadoPor(ORIGEN, pagoId).conClave(clave));
        jdbc.sql("""
                INSERT INTO pago_pendiente (id, familia_id, hijo_id, importe_centimos, origen, movimiento_id)
                OVERRIDING SYSTEM VALUE VALUES (?, ?, ?, ?, 'CANJE', ?)""")
                .params(pagoId, u.familiaId(), u.miembroId(), centimos, m.getId()).update();
        return obtener(u.familiaId(), pagoId);
    }

    /** Un adulto ve los de todos; un hijo, solo los suyos. */
    @Transactional(readOnly = true)
    public List<PagoPendienteDto> listar(UsuarioActual u, String estado) {
        String sql = SELECT_PAGO + " WHERE familia_id = :familia AND estado = :estado"
                + (u.esAdulto() ? "" : " AND hijo_id = :yo") + " ORDER BY creado_en, id";
        var consulta = jdbc.sql(sql).param("familia", u.familiaId()).param("estado", estado);
        if (!u.esAdulto()) {
            consulta = consulta.param("yo", u.miembroId());
        }
        return consulta.query(ServicioPagos::dto).list();
    }

    /** El adulto ha dado el dinero. Si venía de una compra en dinero real, la compra queda entregada. */
    public PagoPendienteDto marcarPagado(UsuarioActual u, long pagoId) {
        Map<String, Object> p = jdbc.sql("SELECT estado, compra_id FROM pago_pendiente WHERE id = ? AND familia_id = ? FOR UPDATE")
                .params(pagoId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (!"PENDIENTE".equals(p.get("estado"))) {
            throw ErrorApi.estadoInvalido("Este pago ya está hecho");
        }
        jdbc.sql("""
                UPDATE pago_pendiente SET estado = 'PAGADO', pagado_por = ?, pagado_en = now(), version = version + 1
                 WHERE id = ?""").params(u.miembroId(), pagoId).update();
        if (p.get("compra_id") != null) {
            jdbc.sql("""
                    UPDATE compra SET estado = 'ENTREGADA', resuelta_por = ?, resuelta_en = now(), version = version + 1
                     WHERE id = ? AND estado = 'PEDIDA'""").params(u.miembroId(), p.get("compra_id")).update();
        }
        return obtener(u.familiaId(), pagoId);
    }

    private PagoPendienteDto obtener(long familiaId, long pagoId) {
        return jdbc.sql(SELECT_PAGO + " WHERE familia_id = ? AND id = ?").params(familiaId, pagoId)
                .query(ServicioPagos::dto).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT_PAGO = """
            SELECT id, hijo_id, importe_centimos, origen, compra_id, estado, creado_en, pagado_en FROM pago_pendiente
            """;

    private static PagoPendienteDto dto(ResultSet rs, int fila) throws SQLException {
        return new PagoPendienteDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getLong("importe_centimos"),
                rs.getString("origen"), (Long) rs.getObject("compra_id"), rs.getString("estado"),
                rs.getObject("creado_en", OffsetDateTime.class), rs.getObject("pagado_en", OffsetDateTime.class));
    }
}
