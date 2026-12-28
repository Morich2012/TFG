package es.upm.tfg.retos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.CategoriaDto;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.estadisticas.ServicioEstadisticas;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.Rol;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.presupuesto.ServicioPresupuestos;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Retos semanales (RF-24). Un adulto propone a un hijo un reto para una semana, con las monedas que
 * gana si lo supera; el hijo lo acepta y, al cerrar la semana, la liquidación lo comprueba con el
 * libro contable. Superarlo paga la recompensa (movimiento RECOMPENSA_RETO del banco al monedero) y
 * publica {@link RetoSuperado} para la experiencia.
 *
 * <p><b>Un trato es un trato.</b> El adulto puede retirar un reto mientras el hijo no lo haya
 * aceptado; aceptado, ya no. Uno por hijo y semana (índice de V9), para que sea un objetivo claro.
 * Lo que no se acepta antes de que acabe la semana caduca.</p>
 *
 * <p><b>Con sentido.</b> Cada tipo pide la mecánica que usa (no hay reto de huchas para quien aún
 * no tiene huchas) y la comprobación usa las mismas cuentas que las estadísticas y el presupuesto.</p>
 */
@Service
public class ServicioRetos {

    /** Experiencia por superar un reto; se guarda en el reto al proponerlo. */
    public static final int PUNTOS_RETO = 50;
    /** Como mucho se propone con cuatro semanas de antelación. */
    static final int SEMANAS_POR_DELANTE = 4;
    static final String ORIGEN = "LIQUIDACION";
    private static final Logger log = LoggerFactory.getLogger(ServicioRetos.class);

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final CalendarioFamilia calendario;
    private final ServicioMecanicas mecanicas;
    private final ServicioEstadisticas estadisticas;
    private final ServicioPresupuestos presupuestos;
    private final ServicioLibro libro;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transaccion;

    public ServicioRetos(JdbcClient jdbc, ServicioFamilia familia, CalendarioFamilia calendario,
            ServicioMecanicas mecanicas, ServicioEstadisticas estadisticas, ServicioPresupuestos presupuestos,
            ServicioLibro libro, ApplicationEventPublisher eventos, PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.calendario = calendario;
        this.mecanicas = mecanicas;
        this.estadisticas = estadisticas;
        this.presupuestos = presupuestos;
        this.libro = libro;
        this.eventos = eventos;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    private record Reto(long id, long familiaId, long hijoId, TipoReto tipo, Long objetivo, Long categoriaId,
            LocalDate semana, long recompensa, int puntos, EstadoReto estado, OffsetDateTime propuestoEn,
            OffsetDateTime aceptadoEn, OffsetDateTime resueltoEn) {
    }

    /** Resultado de comprobar un reto: lo que lleva, la referencia (GASTAR_MENOS) y si lo cumple. */
    record Evaluacion(Long valor, Long referencia, boolean cumple) {
    }

    @Transactional
    public RetoDto proponer(UsuarioActual u, NuevoRetoDto n) {
        Miembro hijo = familia.miembroDeLaFamilia(u, n.hijoId());
        if (hijo.getRol() != Rol.HIJO) {
            throw ErrorApi.datosInvalidos("Los retos son para los hijos");
        }
        TipoReto tipo = n.tipo();
        if (tipo.conObjetivo != (n.objetivo() != null)) {
            throw ErrorApi.datosInvalidos(tipo.conObjetivo ? "Este reto necesita un objetivo"
                    : "Este reto no lleva objetivo");
        }
        if (tipo == TipoReto.TASA_AHORRO && n.objetivo() > 100) {
            throw ErrorApi.datosInvalidos("La tasa de ahorro es un porcentaje: como mucho 100");
        }
        if (tipo.categoria == TipoReto.Categoria.SI && n.categoriaId() == null) {
            throw ErrorApi.datosInvalidos("Este reto necesita una categoría");
        }
        if (tipo.categoria == TipoReto.Categoria.NO && n.categoriaId() != null) {
            throw ErrorApi.datosInvalidos("Este reto no lleva categoría");
        }
        if (n.categoriaId() != null && jdbc.sql("""
                SELECT count(*) FROM categoria WHERE id = ? AND (familia_id IS NULL OR familia_id = ?)""")
                .params(n.categoriaId(), u.familiaId()).query(Long.class).single() == 0) {
            throw ErrorApi.datosInvalidos("La categoría no existe");
        }
        if (tipo.mecanica != null && !mecanicas.activa(hijo.getId(), tipo.mecanica)) {
            throw ErrorApi.datosInvalidos(hijo.getNombre() + " todavía no tiene lo que necesita este reto ("
                    + tipo.mecanica + "): elige otro o adelántaselo en su ficha");
        }
        LocalDate esteLunes = calendario.inicioSemana(u.familiaId());
        LocalDate semana = n.semana() == null ? esteLunes : n.semana();
        if (semana.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw ErrorApi.datosInvalidos("La semana se indica con la fecha de su lunes");
        }
        if (semana.isBefore(esteLunes)) {
            throw ErrorApi.datosInvalidos("Esa semana ya ha pasado");
        }
        if (semana.isAfter(esteLunes.plusWeeks(SEMANAS_POR_DELANTE))) {
            throw ErrorApi.datosInvalidos("Como mucho, " + SEMANAS_POR_DELANTE + " semanas por delante");
        }
        if (jdbc.sql("""
                SELECT count(*) FROM reto WHERE hijo_id = ? AND semana = ? AND estado NOT IN ('RETIRADO', 'CADUCADO')""")
                .params(hijo.getId(), semana).query(Long.class).single() > 0) {
            throw ErrorApi.estadoInvalido(hijo.getNombre() + " ya tiene un reto esa semana: uno cada vez");
        }
        long id = jdbc.sql("""
                INSERT INTO reto (familia_id, hijo_id, tipo, objetivo, categoria_id, semana, recompensa, puntos,
                                  propuesto_por)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), hijo.getId(), tipo.name(), n.objetivo(), n.categoriaId(), semana,
                        n.recompensa(), PUNTOS_RETO, u.miembroId())
                .query(Long.class).single();
        return dto(reto(u.familiaId(), id, false));
    }

    /** Un adulto ve los de la familia (o los de un hijo); un hijo, solo los suyos. */
    @Transactional(readOnly = true)
    public List<RetoDto> listar(UsuarioActual u, Long hijoId, EstadoReto estado) {
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        List<Reto> lista = jdbc.sql("""
                SELECT * FROM reto
                 WHERE familia_id = :familia
                   AND (CAST(:hijo AS BIGINT) IS NULL OR hijo_id = :hijo)
                   AND (CAST(:estado AS VARCHAR) IS NULL OR estado = :estado)
                 ORDER BY semana DESC, id DESC
                 LIMIT 100""")
                .param("familia", u.familiaId()).param("hijo", hijo)
                .param("estado", estado == null ? null : estado.name())
                .query((rs, i) -> reto(rs)).list();
        List<RetoDto> dtos = new ArrayList<>();
        for (Reto r : lista) {
            dtos.add(dto(r));
        }
        return dtos;
    }

    @Transactional(readOnly = true)
    public RetoDto obtener(UsuarioActual u, long retoId) {
        Reto r = reto(u.familiaId(), retoId, false);
        if (!u.esAdulto() && r.hijoId() != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        return dto(r);
    }

    /** El hijo acepta un reto suyo propuesto, mientras dura su semana. */
    @Transactional
    public RetoDto aceptar(UsuarioActual u, long retoId) {
        Reto r = reto(u.familiaId(), retoId, true);
        if (r.hijoId() != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        if (r.estado() != EstadoReto.PROPUESTO || terminada(r)) {
            throw ErrorApi.estadoInvalido("Este reto ya no se puede aceptar");
        }
        jdbc.sql("UPDATE reto SET estado = 'ACEPTADO', aceptado_en = now(), version = version + 1 WHERE id = ?")
                .param(retoId).update();
        return dto(reto(u.familiaId(), retoId, false));
    }

    /** El adulto retira un reto que el hijo aún no ha aceptado. */
    @Transactional
    public RetoDto retirar(UsuarioActual u, long retoId) {
        Reto r = reto(u.familiaId(), retoId, true);
        if (r.estado() != EstadoReto.PROPUESTO) {
            throw ErrorApi.estadoInvalido(r.estado() == EstadoReto.ACEPTADO
                    ? "Ya lo ha aceptado: un reto aceptado es un trato y no se retira"
                    : "Este reto ya está cerrado");
        }
        jdbc.sql("UPDATE reto SET estado = 'RETIRADO', resuelto_en = now(), version = version + 1 WHERE id = ?")
                .param(retoId).update();
        return dto(reto(u.familiaId(), retoId, false));
    }

    /** Cierra los retos de las semanas terminadas de todas las familias. Devuelve cuántos. */
    public int resolverPendientes() {
        List<Long> familias = jdbc.sql("SELECT DISTINCT familia_id FROM reto WHERE estado IN ('PROPUESTO', 'ACEPTADO')")
                .query(Long.class).list();
        int n = 0;
        for (long f : familias) {
            n += resolverFamilia(f, calendario.hoy(f));
        }
        return n;
    }

    /** Cierra, en orden, los retos de la familia cuya semana terminó antes de {@code hoy}. */
    public int resolverFamilia(long familiaId, LocalDate hoy) {
        List<Long> ids = jdbc.sql("""
                SELECT id FROM reto
                 WHERE familia_id = ? AND estado IN ('PROPUESTO', 'ACEPTADO') AND semana + 7 <= ?
                 ORDER BY semana, id""")
                .params(familiaId, hoy).query(Long.class).list();
        int n = 0;
        for (long id : ids) {
            try {
                if (Boolean.TRUE.equals(transaccion.execute(t -> resolver(familiaId, id)))) {
                    n++;
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo cerrar el reto {}", id, e);
            }
        }
        return n;
    }

    private boolean resolver(long familiaId, long id) {
        Reto r = reto(familiaId, id, true);
        if (!TipoReto.ABIERTOS.contains(r.estado())) {
            return false;
        }
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo) VALUES (?, 'RETO', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(familiaId, id, r.semana()).query(Long.class).optional().orElse(null);
        if (liquidacion == null) {
            return false;
        }
        if (r.estado() == EstadoReto.PROPUESTO) {
            jdbc.sql("UPDATE reto SET estado = 'CADUCADO', resuelto_en = now(), version = version + 1 WHERE id = ?")
                    .param(id).update();
            return true;
        }
        if (!evaluar(r).cumple()) {
            jdbc.sql("UPDATE reto SET estado = 'FALLADO', resuelto_en = now(), version = version + 1 WHERE id = ?")
                    .param(id).update();
            return true;
        }
        long monedero = libro.monedero(familiaId, r.hijoId()).orElseThrow();
        long movimiento = libro.registrar(NuevoMovimiento.de(familiaId, libro.banco(familiaId), monedero,
                r.recompensa(), TipoMovimiento.RECOMPENSA_RETO, recortar("Reto superado: " + descripcion(r)), null)
                .originadoPor(ORIGEN, liquidacion)).getId();
        jdbc.sql("""
                UPDATE reto SET estado = 'SUPERADO', movimiento_id = ?, resuelto_en = now(), version = version + 1
                 WHERE id = ?""")
                .params(movimiento, id).update();
        eventos.publishEvent(new RetoSuperado(familiaId, r.hijoId(), id, r.puntos()));
        return true;
    }

    /** Comprueba el reto con el libro, en su semana (de lunes a domingo en la zona de la familia). */
    Evaluacion evaluar(Reto r) {
        ZoneId zona = calendario.zona(r.familiaId());
        Instant desde = r.semana().atStartOfDay(zona).toInstant();
        Instant hasta = r.semana().plusWeeks(1).atStartOfDay(zona).toInstant();
        return switch (r.tipo()) {
            case AHORRAR_CANTIDAD -> {
                long v = ahorradoNeto(r, desde, hasta);
                yield new Evaluacion(v, null, v >= r.objetivo());
            }
            case COMPLETAR_TAREAS -> {
                long v = jdbc.sql("""
                        SELECT count(*) FROM asignacion_tarea a JOIN movimiento m ON m.id = a.movimiento_id
                         WHERE a.hijo_id = ? AND a.estado = 'APROBADA' AND m.creado_en >= ? AND m.creado_en < ?""")
                        .params(r.hijoId(), Timestamp.from(desde), Timestamp.from(hasta)).query(Long.class).single();
                yield new Evaluacion(v, null, v >= r.objetivo());
            }
            case CUMPLIR_PRESUPUESTO ->
                    new Evaluacion(null, null, presupuestos.cumplido(r.hijoId(), r.semana()).orElse(false));
            case NO_GASTAR_EN_CATEGORIA -> {
                long v = Math.max(0, estadisticas.gastosPorCategoria(r.familiaId(), r.hijoId(), desde, hasta)
                        .getOrDefault(r.categoriaId(), 0L));
                yield new Evaluacion(v, null, v == 0);
            }
            case TASA_AHORRO -> {
                ServicioEstadisticas.Totales t = estadisticas.totales(r.familiaId(), r.hijoId(), desde, hasta);
                long v = t.ingresos() <= 0 ? 0
                        : Math.max(0, Math.min(100, (t.ingresos() - t.gastos()) * 100 / t.ingresos()));
                yield new Evaluacion(v, null, t.ingresos() > 0 && v >= r.objetivo());
            }
            case NO_TOCAR_HUCHA -> {
                long v = jdbc.sql("""
                        SELECT count(*) FROM movimiento m JOIN cuenta c ON c.id = m.cuenta_origen_id
                         WHERE c.titular_id = ? AND c.tipo = 'HUCHA' AND m.tipo = 'RETIRADA_HUCHA'
                           AND m.creado_en >= ? AND m.creado_en < ?""")
                        .params(r.hijoId(), Timestamp.from(desde), Timestamp.from(hasta)).query(Long.class).single();
                yield new Evaluacion(v, null, v == 0);
            }
            case SALDO_MINIMO -> {
                long v = saldoMinimo(r, desde, hasta);
                yield new Evaluacion(v, null, v >= r.objetivo());
            }
            case GASTAR_MENOS -> {
                long v = gastado(r, desde, hasta);
                long antes = gastado(r, r.semana().minusWeeks(1).atStartOfDay(zona).toInstant(), desde);
                yield new Evaluacion(v, antes, v < antes);
            }
        };
    }

    /** Lo metido en sus huchas en el intervalo menos lo sacado de ellas. */
    private long ahorradoNeto(Reto r, Instant desde, Instant hasta) {
        return jdbc.sql("""
                SELECT coalesce(sum(CASE WHEN m.tipo = 'AHORRO' AND cd.tipo = 'HUCHA' AND cd.titular_id = :h
                                         THEN m.cantidad END), 0)
                     - coalesce(sum(CASE WHEN m.tipo = 'RETIRADA_HUCHA' AND co.tipo = 'HUCHA' AND co.titular_id = :h
                                         THEN m.cantidad END), 0)
                  FROM movimiento m
                  JOIN cuenta co ON co.id = m.cuenta_origen_id
                  JOIN cuenta cd ON cd.id = m.cuenta_destino_id
                 WHERE m.familia_id = :f AND m.tipo IN ('AHORRO', 'RETIRADA_HUCHA')
                   AND m.creado_en >= :desde AND m.creado_en < :hasta""")
                .param("h", r.hijoId()).param("f", r.familiaId())
                .param("desde", Timestamp.from(desde)).param("hasta", Timestamp.from(hasta))
                .query(Long.class).single();
    }

    /** El menor saldo del monedero en el intervalo: el que tenía al empezar o el menor tras cada movimiento. */
    private long saldoMinimo(Reto r, Instant desde, Instant hasta) {
        long monedero = libro.monedero(r.familiaId(), r.hijoId()).orElseThrow();
        return jdbc.sql("""
                WITH d AS (
                    SELECT creado_en, id, CASE WHEN cuenta_destino_id = :c THEN cantidad ELSE -cantidad END AS delta
                      FROM movimiento
                     WHERE (cuenta_origen_id = :c OR cuenta_destino_id = :c) AND creado_en < :hasta),
                s AS (SELECT creado_en, sum(delta) OVER (ORDER BY creado_en, id) AS saldo FROM d)
                SELECT LEAST(COALESCE((SELECT sum(delta) FROM d WHERE creado_en < :desde), 0),
                             COALESCE((SELECT min(saldo) FROM s WHERE creado_en >= :desde), 9223372036854775807))""")
                .param("c", monedero).param("desde", Timestamp.from(desde)).param("hasta", Timestamp.from(hasta))
                .query(Long.class).single();
    }

    /** Gasto en la categoría del reto o, sin ella, en todas las categorías. */
    private long gastado(Reto r, Instant desde, Instant hasta) {
        Map<Long, Long> gastos = estadisticas.gastosPorCategoria(r.familiaId(), r.hijoId(), desde, hasta);
        if (r.categoriaId() != null) {
            return Math.max(0, gastos.getOrDefault(r.categoriaId(), 0L));
        }
        return gastos.values().stream().mapToLong(v -> Math.max(0, v)).sum();
    }

    private boolean terminada(Reto r) {
        return !r.semana().plusWeeks(1).isAfter(calendario.hoy(r.familiaId()));
    }

    private RetoDto dto(Reto r) {
        RetoDto.Progreso progreso = null;
        if (r.estado() == EstadoReto.ACEPTADO && !terminada(r)) {
            Evaluacion e = evaluar(r);
            progreso = new RetoDto.Progreso(e.valor(), e.referencia(), e.cumple());
        }
        return new RetoDto(r.id(), r.hijoId(), r.tipo(), r.objetivo(), categoria(r.categoriaId()), r.semana(),
                r.recompensa(), r.puntos(), r.estado(), descripcion(r), progreso, r.propuestoEn(), r.aceptadoEn(),
                r.resueltoEn());
    }

    /** El reto en palabras para niños. */
    String descripcion(Reto r) {
        CategoriaDto c = categoria(r.categoriaId());
        return switch (r.tipo()) {
            case AHORRAR_CANTIDAD -> "Mete al menos " + r.objetivo() + " bellotas en tus huchas esta semana";
            case COMPLETAR_TAREAS -> "Completa al menos " + r.objetivo() + " tareas esta semana";
            case CUMPLIR_PRESUPUESTO -> "Termina la semana dentro de tu presupuesto";
            case NO_GASTAR_EN_CATEGORIA -> "No gastes nada en «" + c.nombre() + "» esta semana";
            case TASA_AHORRO -> "Guarda al menos el " + r.objetivo() + " % de lo que ganes esta semana";
            case NO_TOCAR_HUCHA -> "No saques dinero de tus huchas esta semana";
            case SALDO_MINIMO -> "Que tu monedero no baje de " + r.objetivo() + " bellotas en toda la semana";
            case GASTAR_MENOS -> c == null ? "Gasta menos que la semana pasada"
                    : "Gasta menos en «" + c.nombre() + "» que la semana pasada";
        };
    }

    private static String recortar(String texto) {
        return texto.length() <= 140 ? texto : texto.substring(0, 139) + "…";
    }

    private CategoriaDto categoria(Long id) {
        if (id == null) {
            return null;
        }
        return jdbc.sql("SELECT id, nombre, icono FROM categoria WHERE id = ?").param(id)
                .query((rs, i) -> new CategoriaDto(rs.getLong(1), rs.getString(2), rs.getString(3))).single();
    }

    private Reto reto(long familiaId, long id, boolean bloquear) {
        return jdbc.sql("SELECT * FROM reto WHERE id = ? AND familia_id = ?" + (bloquear ? " FOR UPDATE" : ""))
                .params(id, familiaId).query((rs, i) -> reto(rs)).optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static Reto reto(ResultSet rs) throws SQLException {
        return new Reto(rs.getLong("id"), rs.getLong("familia_id"), rs.getLong("hijo_id"),
                TipoReto.valueOf(rs.getString("tipo")), rs.getObject("objetivo", Long.class),
                rs.getObject("categoria_id", Long.class), rs.getObject("semana", LocalDate.class),
                rs.getLong("recompensa"), rs.getInt("puntos"), EstadoReto.valueOf(rs.getString("estado")),
                rs.getObject("propuesto_en", OffsetDateTime.class), rs.getObject("aceptado_en", OffsetDateTime.class),
                rs.getObject("resuelto_en", OffsetDateTime.class));
    }
}
