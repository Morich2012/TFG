package es.upm.tfg.tienda;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Suscripciones (mecánica SUSCRIPCIONES, concepto «gasto recurrente»). Un gasto pequeño que se
 * repite cada semana sin pensarlo suma mucho: la app enseña cuánto al mes y al año, y darse de
 * baja está siempre a un toque.
 *
 * <p>Suscribirse cobra la primera semana; los lunes siguientes se cobra solo al precio del momento
 * ({@link #cobrarFamilia}). Cada cobro es una compra que el adulto entrega como las demás. Si no
 * llega el saldo (o no quedan existencias), la suscripción se pausa: no hay deudas, y reactivarla
 * cobra esa semana.</p>
 */
@Service
@Transactional
public class ServicioSuscripciones {

    private final JdbcClient jdbc;
    private final ServicioCompras compras;
    private final CalendarioFamilia calendario;
    private final ApplicationEventPublisher eventos;

    public ServicioSuscripciones(JdbcClient jdbc, ServicioCompras compras, CalendarioFamilia calendario,
            ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.compras = compras;
        this.calendario = calendario;
        this.eventos = eventos;
    }

    /** 5 a la semana: 52 semanas al año y, de media, 52/12 al mes (redondeado). */
    static long alMes(long semanal) {
        return Math.round(semanal * 52 / 12.0);
    }

    static long alAnio(long semanal) {
        return semanal * 52;
    }

    public SuscripcionDto suscribir(UsuarioActual u, long recompensaId) {
        ServicioCompras.Recompensa r = compras.bloquearRecompensa(u.familiaId(), recompensaId);
        if (r.archivada() || !r.suscripcion()) {
            throw ErrorApi.estadoInvalido("«" + r.nombre() + "» no es una suscripción de la tienda");
        }
        boolean viva = jdbc.sql("SELECT count(*) FROM suscripcion WHERE hijo_id = ? AND recompensa_id = ? AND estado <> 'CANCELADA'")
                .params(u.miembroId(), recompensaId).query(Long.class).single() > 0;
        if (viva) {
            throw ErrorApi.estadoInvalido("Ya estás suscrito a «" + r.nombre() + "»");
        }
        long id = jdbc.sql("""
                INSERT INTO suscripcion (familia_id, hijo_id, recompensa_id, proximo_cobro) VALUES (?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), recompensaId, proximoLunes(u.familiaId()))
                .query(Long.class).single();
        compras.cobrar(u.familiaId(), u.miembroId(), r, null, id);
        return obtener(u.familiaId(), id);
    }

    /** Un adulto ve las de todos (o las de un hijo); un hijo, las suyas. Sin estado: las no canceladas. */
    @Transactional(readOnly = true)
    public List<SuscripcionDto> listar(UsuarioActual u, String estado, Long hijoId) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE s.familia_id = :familia");
        Map<String, Object> p = new HashMap<>();
        p.put("familia", u.familiaId());
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        if (hijo != null) {
            sql.append(" AND s.hijo_id = :hijo");
            p.put("hijo", hijo);
        }
        if (estado != null) {
            sql.append(" AND s.estado = :estado");
            p.put("estado", estado);
        } else {
            sql.append(" AND s.estado <> 'CANCELADA'");
        }
        sql.append(" ORDER BY s.creada_en, s.id");
        return jdbc.sql(sql.toString()).params(p).query(ServicioSuscripciones::dto).list();
    }

    /**
     * Darse de baja (el hijo o un adulto) o reactivar una pausada (el hijo, pagando la semana). Una
     * baja no devuelve nada: la semana pagada ya se ha disfrutado.
     */
    public SuscripcionDto cambiarEstado(UsuarioActual u, long suscripcionId, String estado) {
        Map<String, Object> s = jdbc.sql("""
                SELECT hijo_id, recompensa_id, estado FROM suscripcion WHERE id = ? AND familia_id = ? FOR UPDATE""")
                .params(suscripcionId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        long hijo = ((Number) s.get("hijo_id")).longValue();
        if (!u.esAdulto() && hijo != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        String actual = (String) s.get("estado");
        if ("CANCELADA".equals(actual)) {
            throw ErrorApi.estadoInvalido("Ya te diste de baja de esta suscripción");
        }
        if ("CANCELADA".equals(estado)) {
            jdbc.sql("UPDATE suscripcion SET estado = 'CANCELADA', cancelada_en = now() WHERE id = ?")
                    .param(suscripcionId).update();
            if (!u.esAdulto()) {
                eventos.publishEvent(new SuscripcionCancelada(u.familiaId(), hijo, suscripcionId));
            }
            return obtener(u.familiaId(), suscripcionId);
        }
        if (u.esAdulto()) {
            throw ErrorApi.estadoInvalido("Solo el hijo puede reactivar su suscripción");
        }
        if ("ACTIVA".equals(actual)) {
            return obtener(u.familiaId(), suscripcionId);
        }
        ServicioCompras.Recompensa r = compras.bloquearRecompensa(u.familiaId(), ((Number) s.get("recompensa_id")).longValue());
        compras.cobrar(u.familiaId(), hijo, r, null, suscripcionId);
        jdbc.sql("UPDATE suscripcion SET estado = 'ACTIVA', proximo_cobro = ? WHERE id = ?")
                .params(proximoLunes(u.familiaId()), suscripcionId).update();
        return obtener(u.familiaId(), suscripcionId);
    }

    /** Cobra lo que toque en todas las familias. Devuelve cuántos cobros se han hecho. */
    public int cobrarPendientes() {
        List<Long> familias = jdbc.sql("SELECT DISTINCT familia_id FROM suscripcion WHERE estado = 'ACTIVA' ORDER BY 1")
                .query(Long.class).list();
        int cobros = 0;
        for (long f : familias) {
            cobros += cobrarFamilia(f, calendario.hoy(f));
        }
        return cobros;
    }

    /**
     * Cobra las suscripciones activas con cobro pendiente hasta {@code hoy}, una semana tras otra
     * (si el servidor estuvo parado). Se para en la primera semana que no se puede pagar.
     */
    public int cobrarFamilia(long familiaId, LocalDate hoy) {
        List<Map<String, Object>> pendientes = jdbc.sql("""
                SELECT id, hijo_id, recompensa_id, proximo_cobro FROM suscripcion
                 WHERE familia_id = ? AND estado = 'ACTIVA' AND proximo_cobro <= ? ORDER BY id FOR UPDATE""")
                .params(familiaId, hoy).query().listOfRows();
        int cobros = 0;
        for (Map<String, Object> s : pendientes) {
            long id = ((Number) s.get("id")).longValue();
            long hijo = ((Number) s.get("hijo_id")).longValue();
            LocalDate cobro = ((java.sql.Date) s.get("proximo_cobro")).toLocalDate();
            while (!cobro.isAfter(hoy)) {
                ServicioCompras.Recompensa r = compras.bloquearRecompensa(familiaId, ((Number) s.get("recompensa_id")).longValue());
                if (r.archivada() || !r.suscripcion()) {
                    jdbc.sql("UPDATE suscripcion SET estado = 'CANCELADA', cancelada_en = now() WHERE id = ?").param(id).update();
                    break;
                }
                if (!puedePagar(familiaId, hijo, r)) {
                    jdbc.sql("UPDATE suscripcion SET estado = 'PAUSADA' WHERE id = ?").param(id).update();
                    break;
                }
                compras.cobrar(familiaId, hijo, r, null, id);
                cobros++;
                cobro = cobro.plusWeeks(1);
                jdbc.sql("UPDATE suscripcion SET proximo_cobro = ? WHERE id = ?").params(cobro, id).update();
            }
        }
        return cobros;
    }

    private boolean puedePagar(long familiaId, long hijo, ServicioCompras.Recompensa r) {
        if (r.existencias() != null && r.existencias() == 0) {
            return false;
        }
        long saldo = jdbc.sql("SELECT saldo FROM cuenta WHERE familia_id = ? AND titular_id = ? AND tipo = 'MONEDERO'")
                .params(familiaId, hijo).query(Long.class).optional().orElse(0L);
        int mpe = jdbc.sql("SELECT monedas_por_euro FROM familia WHERE id = ?").param(familiaId).query(Integer.class).single();
        return saldo >= r.precio()
                && (r.tipo() != TipoRecompensa.DINERO_REAL || TipoDeCambio.centimosExactos(r.precio(), mpe));
    }

    private LocalDate proximoLunes(long familiaId) {
        return calendario.hoy(familiaId).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    private SuscripcionDto obtener(long familiaId, long id) {
        return jdbc.sql(SELECT + " WHERE s.familia_id = ? AND s.id = ?").params(familiaId, id)
                .query(ServicioSuscripciones::dto).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT = """
            SELECT s.id, s.hijo_id, s.recompensa_id, r.nombre, r.precio, s.estado, s.proximo_cobro, s.creada_en,
                   (SELECT count(*) FROM compra c WHERE c.suscripcion_id = s.id AND c.estado <> 'CANCELADA') AS cobros,
                   (SELECT COALESCE(sum(c.precio_pagado), 0) FROM compra c
                     WHERE c.suscripcion_id = s.id AND c.estado <> 'CANCELADA') AS gastado
              FROM suscripcion s
              JOIN recompensa r ON r.id = s.recompensa_id
            """;

    private static SuscripcionDto dto(ResultSet rs, int fila) throws SQLException {
        long precio = rs.getLong("precio");
        return new SuscripcionDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getLong("recompensa_id"),
                rs.getString("nombre"), precio, alMes(precio), alAnio(precio), rs.getString("estado"),
                rs.getObject("proximo_cobro", LocalDate.class), rs.getObject("creada_en", OffsetDateTime.class),
                rs.getInt("cobros"), rs.getLong("gastado"));
    }
}
