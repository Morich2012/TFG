package es.upm.tfg.tienda;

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

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.Movimiento;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Compras de la tienda (RF-15, RF-16) y su ciclo: PEDIDA → ENTREGADA (un adulto da la recompensa)
 * o CANCELADA (se devuelven las monedas con un movimiento DEVOLUCION_COMPRA).
 *
 * <p>Comprar es una sola transacción: bloquea la recompensa (dos hermanos no se llevan la última
 * a la vez), cobra con un movimiento monedero → banco con la categoría de la recompensa, resta una
 * existencia y crea la compra. Si es dinero real, apunta además lo que los padres deben (RF-36).</p>
 */
@Service
@Transactional
public class ServicioCompras {

    /** Valor de movimiento.origen_tipo en cobros y devoluciones de compras. */
    static final String ORIGEN = "COMPRA";

    private final ServicioLibro libro;
    private final TipoDeCambio cambio;
    private final ApplicationEventPublisher eventos;
    private final JdbcClient jdbc;
    private final ServicioDeseos deseos;
    private final ServicioRecompensas recompensas;

    public ServicioCompras(ServicioLibro libro, TipoDeCambio cambio, ApplicationEventPublisher eventos,
            JdbcClient jdbc, ServicioDeseos deseos, ServicioRecompensas recompensas) {
        this.recompensas = recompensas;
        this.deseos = deseos;
        this.libro = libro;
        this.cambio = cambio;
        this.eventos = eventos;
        this.jdbc = jdbc;
    }

    public CompraDto comprar(UsuarioActual u, CompraPeticion p, String clave) {
        var repetido = libro.porClave(u.familiaId(), clave);
        if (repetido.isPresent()) {
            Movimiento m = repetido.get();
            if (!ORIGEN.equals(m.getOrigenTipo()) || m.getTipo() != TipoMovimiento.COMPRA) {
                throw ErrorApi.estadoInvalido("Esta operación ya se hizo con otros datos. Actualiza la pantalla y prueba otra vez");
            }
            CompraDto c = obtener(u.familiaId(), m.getOrigenId());
            return c.conMensaje(saldoMonedero(u), null);
        }
        Recompensa r = bloquearRecompensa(u.familiaId(), p.recompensaId());
        if (p.esPack()) {
            if (r.packUnidades() == null) {
                throw ErrorApi.estadoInvalido("«" + r.nombre() + "» no se vende en pack");
            }
            if (!recompensas.conPacks(u)) {
                throw new ErrorApi(CodigoError.MECANICA_BLOQUEADA, "Comparar precios: todavía no puedes comprar packs");
            }
            r = r.comoPack();
        }
        if (recompensas.conEscasez(u)) {
            r = r.conPrecio(Escasez.precio(r.precio(), r.existencias()));
        }
        if (r.archivada()) {
            throw ErrorApi.estadoInvalido("«" + r.nombre() + "» ya no está en la tienda");
        }
        if (r.existencias() != null && r.existencias() < r.unidades()) {
            throw new ErrorApi(CodigoError.AGOTADA, r.existencias() == 0 ? "No quedan existencias de «" + r.nombre() + "»"
                    : "Solo quedan " + r.existencias() + " de «" + r.nombre() + "»: no llega para el pack");
        }
        if (p.precioEsperado() != null && p.precioEsperado() != r.precio()) {
            throw new ErrorApi(CodigoError.PRECIO_CAMBIADO, "«" + r.nombre() + "» ahora cuesta " + r.precio() + " bellotas");
        }
        if (r.suscripcion()) {
            throw ErrorApi.estadoInvalido("«" + r.nombre() + "» es una suscripción: se paga cada semana");
        }
        var deseo = deseos.comprobarAntesDeComprar(u, r.id());
        long compraId = cobrar(u.familiaId(), u.miembroId(), r, clave, null);
        deseo.ifPresent(d -> deseos.marcarComprado(d, compraId));
        return obtener(u.familiaId(), compraId).conMensaje(saldoMonedero(u), costeDeOportunidad(u, r.precio()));
    }

    /**
     * Cobra una recompensa ya bloqueada y crea la compra (también los cobros semanales de las
     * suscripciones, con {@code suscripcionId}). Devuelve el id de la compra.
     */
    long cobrar(long familiaId, long hijoId, Recompensa r, String clave, Long suscripcionId) {
        if (r.existencias() != null && r.existencias() < r.unidades()) {
            throw new ErrorApi(CodigoError.AGOTADA, "No quedan existencias de «" + r.nombre() + "»");
        }
        int mpe = cambio.monedasPorEuro(familiaId);
        if (r.tipo() == TipoRecompensa.DINERO_REAL && !TipoDeCambio.centimosExactos(r.precio(), mpe)) {
            throw ErrorApi.estadoInvalido("El precio de «" + r.nombre() + "» no da céntimos exactos con el cambio actual;"
                    + " pide a tus padres que lo revisen");
        }
        long monedero = libro.monedero(familiaId, hijoId).orElseThrow(ErrorApi::noEncontrado);

        // El id de la compra se pide antes para que el movimiento la referencie (origen_id) y la
        // compra al movimiento (movimiento_id), las dos en la misma transacción.
        long compraId = jdbc.sql("SELECT nextval(pg_get_serial_sequence('compra', 'id'))").query(Long.class).single();
        String concepto = suscripcionId != null ? r.nombre() + " (suscripción)"
                : r.unidades() > 1 ? r.nombre() + " (pack de " + r.unidades() + ")" : r.nombre();
        Movimiento cobro = libro.registrar(NuevoMovimiento.de(familiaId, monedero, libro.banco(familiaId),
                r.precio(), TipoMovimiento.COMPRA, concepto, hijoId)
                .conCategoria(r.categoriaId()).originadoPor(ORIGEN, compraId).conClave(clave));
        jdbc.sql("""
                INSERT INTO compra (id, familia_id, recompensa_id, hijo_id, precio_pagado, movimiento_id, suscripcion_id,
                                    unidades)
                OVERRIDING SYSTEM VALUE VALUES (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(compraId, familiaId, r.id(), hijoId, r.precio(), cobro.getId(), suscripcionId, r.unidades())
                .update();
        if (r.existencias() != null) {
            jdbc.sql("UPDATE recompensa SET existencias = existencias - ? WHERE id = ?").params(r.unidades(), r.id()).update();
        }
        if (r.tipo() == TipoRecompensa.DINERO_REAL) {
            jdbc.sql("""
                    INSERT INTO pago_pendiente (familia_id, hijo_id, importe_centimos, origen, compra_id, movimiento_id)
                    VALUES (?, ?, ?, 'COMPRA', ?, ?)""")
                    .params(familiaId, hijoId, TipoDeCambio.aCentimos(r.precio(), mpe), compraId, cobro.getId())
                    .update();
        }
        eventos.publishEvent(new CompraRealizada(familiaId, compraId, hijoId, r.id(), r.precio(),
                r.categoriaId(), cobro.getId()));
        return compraId;
    }

    /** Un adulto ve todas (o las de un hijo); un hijo, solo las suyas. */
    @Transactional(readOnly = true)
    public List<CompraDto> listar(UsuarioActual u, EstadoCompra estado, Long hijoId) {
        StringBuilder sql = new StringBuilder(SELECT_COMPRA).append(" WHERE c.familia_id = :familia");
        Map<String, Object> p = new HashMap<>();
        p.put("familia", u.familiaId());
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        if (hijo != null) {
            sql.append(" AND c.hijo_id = :hijo");
            p.put("hijo", hijo);
        }
        if (estado != null) {
            sql.append(" AND c.estado = :estado");
            p.put("estado", estado.name());
        }
        sql.append(" ORDER BY c.pedida_en DESC, c.id DESC");
        return jdbc.sql(sql.toString()).params(p).query(ServicioCompras::dto).list();
    }

    /**
     * El adulto da la recompensa. Si era dinero real, darla es pagarla: el pago pendiente queda
     * también saldado.
     */
    public CompraDto entregar(UsuarioActual u, long compraId) {
        bloquearPedida(u, compraId);
        jdbc.sql("""
                UPDATE compra SET estado = 'ENTREGADA', resuelta_por = ?, resuelta_en = now(), version = version + 1
                 WHERE id = ?""").params(u.miembroId(), compraId).update();
        jdbc.sql("""
                UPDATE pago_pendiente SET estado = 'PAGADO', pagado_por = ?, pagado_en = now(), version = version + 1
                 WHERE compra_id = ? AND estado = 'PENDIENTE'""").params(u.miembroId(), compraId).update();
        return obtener(u.familiaId(), compraId);
    }

    /**
     * Cancela una compra aún no entregada: devuelve las monedas al monedero con un movimiento
     * DEVOLUCION_COMPRA (el cobro original no se toca, RNF-09), repone la existencia y borra el
     * pago pendiente si lo había, porque ya no se debe nada.
     */
    public CompraDto cancelar(UsuarioActual u, long compraId) {
        Map<String, Object> c = bloquearPedida(u, compraId);
        long hijo = ((Number) c.get("hijo_id")).longValue();
        long monedero = libro.monedero(u.familiaId(), hijo)
                .orElseThrow(() -> ErrorApi.estadoInvalido("El hijo ya no está en la familia"));
        Movimiento devolucion = libro.registrar(NuevoMovimiento.de(u.familiaId(), libro.banco(u.familiaId()), monedero,
                ((Number) c.get("precio_pagado")).longValue(), TipoMovimiento.DEVOLUCION_COMPRA,
                "Devolución: " + c.get("nombre"), u.miembroId())
                .conCategoria(((Number) c.get("categoria_id")).longValue()).originadoPor(ORIGEN, compraId));
        jdbc.sql("""
                UPDATE compra SET estado = 'CANCELADA', devolucion_id = ?, resuelta_por = ?, resuelta_en = now(),
                       version = version + 1
                 WHERE id = ?""").params(devolucion.getId(), u.miembroId(), compraId).update();
        jdbc.sql("UPDATE recompensa SET existencias = existencias + ? WHERE id = ? AND existencias IS NOT NULL")
                .params(c.get("unidades"), c.get("recompensa_id")).update();
        jdbc.sql("DELETE FROM pago_pendiente WHERE compra_id = ? AND estado = 'PENDIENTE'").param(compraId).update();
        return obtener(u.familiaId(), compraId);
    }

    CompraDto obtener(long familiaId, long compraId) {
        return jdbc.sql(SELECT_COMPRA + " WHERE c.familia_id = ? AND c.id = ?").params(familiaId, compraId)
                .query(ServicioCompras::dto).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    /**
     * El mensaje educativo tras comprar (CU-16, paso 5): qué habría pasado con esas monedas en la
     * hucha más cercana a su meta o, si no tiene huchas, cuánto trabajo representan.
     */
    String costeDeOportunidad(UsuarioActual u, long precio) {
        var hucha = jdbc.sql("""
                SELECT nombre, meta - saldo AS falta FROM cuenta
                 WHERE familia_id = ? AND titular_id = ? AND tipo = 'HUCHA' AND cerrada_en IS NULL AND saldo < meta
                 ORDER BY meta - saldo, id LIMIT 1""")
                .params(u.familiaId(), u.miembroId())
                .query((rs, i) -> new Object[] {rs.getString("nombre"), rs.getLong("falta")}).optional();
        if (hucha.isPresent()) {
            String nombre = (String) hucha.get()[0];
            long falta = (Long) hucha.get()[1];
            if (precio >= falta) {
                return "Con estas " + precio + " bellotas habrías completado tu hucha «" + nombre + "»";
            }
            return "Si hubieras ahorrado estas " + precio + " bellotas, te faltarían " + (falta - precio)
                    + " en vez de " + falta + " para tu hucha «" + nombre + "»";
        }
        Double media = jdbc.sql("""
                SELECT avg(t.recompensa) FROM tarea t JOIN tarea_hijo th ON th.tarea_id = t.id
                 WHERE t.familia_id = ? AND th.hijo_id = ? AND t.archivada_en IS NULL""")
                .params(u.familiaId(), u.miembroId()).query(Double.class).optional().orElse(null);
        if (media == null || media <= 0) {
            return null;
        }
        long tareas = Math.max(1, Math.round(precio / media));
        return "Estas " + precio + " bellotas equivalen a " + (tareas == 1 ? "una tarea" : "unas " + tareas + " tareas")
                + " de las tuyas";
    }

    private long saldoMonedero(UsuarioActual u) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE familia_id = ? AND titular_id = ? AND tipo = 'MONEDERO'")
                .params(u.familiaId(), u.miembroId()).query(Long.class).optional().orElse(0L);
    }

    /** {@code unidades}: 1, o las del pack si se compra el pack ({@link #comoPack()}). */
    record Recompensa(long id, String nombre, TipoRecompensa tipo, long categoriaId, long precio,
            Integer existencias, boolean archivada, boolean suscripcion, Integer packUnidades, Long packPrecio,
            int unidades) {

        Recompensa conPrecio(long nuevo) {
            return new Recompensa(id, nombre, tipo, categoriaId, nuevo, existencias, archivada, suscripcion,
                    packUnidades, packPrecio, unidades);
        }

        Recompensa comoPack() {
            return new Recompensa(id, nombre, tipo, categoriaId, packPrecio, existencias, archivada, suscripcion,
                    packUnidades, packPrecio, packUnidades);
        }
    }

    /** SELECT ... FOR UPDATE: dos compras simultáneas de la misma recompensa van una detrás de otra. */
    Recompensa bloquearRecompensa(long familiaId, long recompensaId) {
        return jdbc.sql("""
                SELECT id, nombre, tipo, categoria_id, precio, existencias, archivada_en, suscripcion, pack_unidades,
                       pack_precio FROM recompensa
                 WHERE id = ? AND familia_id = ? FOR UPDATE""")
                .params(recompensaId, familiaId)
                .query((rs, i) -> new Recompensa(rs.getLong("id"), rs.getString("nombre"),
                        TipoRecompensa.valueOf(rs.getString("tipo")), rs.getLong("categoria_id"), rs.getLong("precio"),
                        (Integer) rs.getObject("existencias"), rs.getObject("archivada_en") != null,
                        rs.getBoolean("suscripcion"), (Integer) rs.getObject("pack_unidades"),
                        (Long) rs.getObject("pack_precio"), 1))
                .optional().orElseThrow(ErrorApi::noEncontrado);
    }

    /** Bloquea la compra; tiene que estar PEDIDA. */
    private Map<String, Object> bloquearPedida(UsuarioActual u, long compraId) {
        Map<String, Object> c = jdbc.sql("""
                SELECT c.estado, c.hijo_id, c.precio_pagado, c.recompensa_id, c.unidades, r.nombre, r.categoria_id
                  FROM compra c JOIN recompensa r ON r.id = c.recompensa_id
                 WHERE c.id = ? AND c.familia_id = ? FOR UPDATE OF c""")
                .params(compraId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (!"PEDIDA".equals(c.get("estado"))) {
            throw ErrorApi.estadoInvalido("La compra ya está " + c.get("estado").toString().toLowerCase());
        }
        return c;
    }

    private static final String SELECT_COMPRA = """
            SELECT c.id, c.recompensa_id, r.nombre, c.hijo_id, c.precio_pagado, c.estado, c.pedida_en, c.resuelta_en, c.unidades,
                   (SELECT p.id FROM pago_pendiente p WHERE p.compra_id = c.id) AS pago_id
              FROM compra c
              JOIN recompensa r ON r.id = c.recompensa_id
            """;

    private static CompraDto dto(ResultSet rs, int fila) throws SQLException {
        return new CompraDto(rs.getLong("id"), rs.getLong("recompensa_id"), rs.getString("nombre"),
                rs.getLong("hijo_id"), rs.getLong("precio_pagado"), EstadoCompra.valueOf(rs.getString("estado")),
                rs.getObject("pedida_en", OffsetDateTime.class), rs.getObject("resuelta_en", OffsetDateTime.class),
                (Long) rs.getObject("pago_id"), null, null, rs.getInt("unidades"));
    }
}
