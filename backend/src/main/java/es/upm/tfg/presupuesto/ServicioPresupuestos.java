package es.upm.tfg.presupuesto;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.CategoriaDto;
import es.upm.tfg.estadisticas.ServicioEstadisticas;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.Rol;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Presupuesto semanal por categorías (RF-21, CU-24, CU-25).
 *
 * <p><b>Gasto.</b> El de cada categoría sale del libro con las reglas de las estadísticas (las
 * devoluciones restan, las correcciones anulan el original); lo que sale sin categoría, como un
 * ajuste de los padres, no cuenta. Gastar en una categoría sin partida cuenta como salirse del
 * presupuesto (CU-24, 2a): aparece como una partida de límite 0.</p>
 *
 * <p><b>Avisos.</b> El presupuesto no bloquea compras: la app avisa antes de comprar si la compra
 * pasa del 80 % o del 100 % de su partida. Las columnas {@code aviso_80_en} y
 * {@code aviso_100_en} quedan para las notificaciones (RF-28).</p>
 *
 * <p><b>Sin trampas.</b> Una semana empezada solo permite bajar límites (o quitar partidas), no
 * subirlos ni añadir partidas con límite; y solo da experiencia si el presupuesto se hizo antes del
 * primer gasto de la semana. Si no, bastaría con hacerlo el domingo con lo ya gastado.</p>
 *
 * <p><b>Cierre.</b> El domingo a las 23:59 de la familia la semana se cierra: la siguiente
 * liquidación anota si se cumplió y, si se cumplió y contaba, publica {@link PresupuestoCumplido}.</p>
 */
@Service
public class ServicioPresupuestos {

    /** Como mucho se planifica cuatro semanas por delante. */
    static final int SEMANAS_POR_DELANTE = 4;
    private static final Logger log = LoggerFactory.getLogger(ServicioPresupuestos.class);

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final CalendarioFamilia calendario;
    private final ServicioEstadisticas estadisticas;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transaccion;

    public ServicioPresupuestos(JdbcClient jdbc, ServicioFamilia familia, CalendarioFamilia calendario,
            ServicioEstadisticas estadisticas, ApplicationEventPublisher eventos,
            PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.calendario = calendario;
        this.estadisticas = estadisticas;
        this.eventos = eventos;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    private record Fila(long id, long familiaId, long hijoId, LocalDate semana, Boolean cumplido,
            OffsetDateTime creadoEn) {
    }

    /** Lo calculado de una semana: partidas con su gasto, si se cumple y si cuenta para la experiencia. */
    private record Calculo(List<PresupuestoDto.Partida> partidas, boolean cumplido, boolean cuentaParaLogros) {
    }

    /** Un adulto ve el de cualquier hijo; un hijo, solo el suyo (si no, 404). */
    @Transactional(readOnly = true)
    public PresupuestoDto obtener(UsuarioActual u, long hijoId, String semana) {
        if (!u.esAdulto() && hijoId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        hijo(u, hijoId);
        LocalDate lunes = lunes(u.familiaId(), semana);
        Fila f = fila(hijoId, lunes, false);
        if (f == null) {
            throw ErrorApi.noEncontrado();
        }
        return dto(f, calendario.hoy(u.familiaId()));
    }

    /**
     * El hijo reparte lo que piensa gastar en la semana. Se puede rehacer mientras la semana no ha
     * empezado; empezada, solo se pueden bajar los límites.
     */
    @Transactional
    public PresupuestoDto definir(UsuarioActual u, long hijoId, String semana, DefinirPresupuestoDto d) {
        if (hijoId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        hijo(u, hijoId);
        LocalDate lunes = lunes(u.familiaId(), semana);
        LocalDate hoy = calendario.hoy(u.familiaId());
        if (!lunes.plusWeeks(1).isAfter(hoy)) {
            throw new ErrorApi(CodigoError.SEMANA_CERRADA,
                    "Esa semana ya ha terminado: haz el presupuesto de esta semana o de la siguiente");
        }
        LocalDate esteLunes = hoy.with(DayOfWeek.MONDAY);
        if (lunes.isAfter(esteLunes.plusWeeks(SEMANAS_POR_DELANTE))) {
            throw ErrorApi.datosInvalidos("Como mucho puedes planificar " + SEMANAS_POR_DELANTE + " semanas por delante");
        }
        Map<Long, Long> limites = new LinkedHashMap<>();
        Set<Long> validas = new HashSet<>(jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL OR familia_id = ?")
                .param(u.familiaId()).query(Long.class).list());
        for (DefinirPresupuestoDto.PartidaNueva p : d.partidas()) {
            if (!validas.contains(p.categoriaId())) {
                throw ErrorApi.datosInvalidos("La categoría " + p.categoriaId() + " no existe");
            }
            if (limites.put(p.categoriaId(), p.limite()) != null) {
                throw ErrorApi.datosInvalidos("Cada categoría solo puede tener una partida");
            }
        }

        Fila existente = fila(hijoId, lunes, true);
        if (existente != null && !lunes.isAfter(hoy)) {
            Map<Long, Long> antes = partidas(existente.id());
            for (Map.Entry<Long, Long> e : limites.entrySet()) {
                if (e.getValue() > antes.getOrDefault(e.getKey(), 0L)) {
                    throw ErrorApi.estadoInvalido("La semana ya ha empezado: puedes bajar un límite o quitar "
                            + "una partida, pero no subirlo ni añadir partidas nuevas");
                }
            }
        }
        long id;
        if (existente == null) {
            id = jdbc.sql("""
                    INSERT INTO presupuesto (familia_id, hijo_id, semana) VALUES (?, ?, ?)
                    ON CONFLICT ON CONSTRAINT presupuesto_semana_uq DO UPDATE SET semana = EXCLUDED.semana
                    RETURNING id""")
                    .params(u.familiaId(), hijoId, lunes).query(Long.class).single();
        } else {
            id = existente.id();
        }
        jdbc.sql("DELETE FROM partida_presupuesto WHERE presupuesto_id = ?").param(id).update();
        for (Map.Entry<Long, Long> e : limites.entrySet()) {
            jdbc.sql("INSERT INTO partida_presupuesto (presupuesto_id, categoria_id, limite) VALUES (?, ?, ?)")
                    .params(id, e.getKey(), e.getValue()).update();
        }
        return dto(fila(hijoId, lunes, false), hoy);
    }

    /**
     * Si el hijo cumplió su presupuesto de esa semana (o, con la semana abierta, si lo va cumpliendo);
     * vacío si no tenía. Lo usan los retos.
     */
    @Transactional(readOnly = true)
    public Optional<Boolean> cumplido(long hijoId, LocalDate semana) {
        Fila f = fila(hijoId, semana, false);
        if (f == null) {
            return Optional.empty();
        }
        return Optional.of(f.cumplido() != null ? f.cumplido() : calcular(f).cumplido());
    }

    /** Cierra las semanas terminadas de todas las familias. Devuelve cuántas se han cerrado. */
    public int cerrarPendientes() {
        List<Long> familias = jdbc.sql("SELECT DISTINCT familia_id FROM presupuesto WHERE cumplido IS NULL")
                .query(Long.class).list();
        int cerrados = 0;
        for (long f : familias) {
            cerrados += cerrarFamilia(f, calendario.hoy(f));
        }
        return cerrados;
    }

    /** Cierra, en orden, los presupuestos de la familia cuya semana terminó antes de {@code hoy}. */
    public int cerrarFamilia(long familiaId, LocalDate hoy) {
        List<Long> ids = jdbc.sql("""
                SELECT id FROM presupuesto
                 WHERE familia_id = ? AND cumplido IS NULL AND semana + 7 <= ? ORDER BY semana, id""")
                .params(familiaId, hoy).query(Long.class).list();
        int cerrados = 0;
        for (long id : ids) {
            try {
                if (Boolean.TRUE.equals(transaccion.execute(t -> cerrar(id, hoy)))) {
                    cerrados++;
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo cerrar el presupuesto {}", id, e);
            }
        }
        return cerrados;
    }

    private boolean cerrar(long id, LocalDate hoy) {
        Fila f = jdbc.sql("""
                SELECT id, familia_id, hijo_id, semana, cumplido, creado_en FROM presupuesto
                 WHERE id = ? FOR UPDATE""")
                .param(id).query((rs, i) -> fila(rs)).single();
        if (f.cumplido() != null) {
            return false;
        }
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo)
                VALUES (?, 'CIERRE_PRESUPUESTO', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(f.familiaId(), f.id(), f.semana()).query(Long.class).optional().orElse(null);
        if (liquidacion == null) {
            return false;
        }
        Calculo c = calcular(f);
        jdbc.sql("UPDATE presupuesto SET cumplido = ? WHERE id = ?").params(c.cumplido(), f.id()).update();
        if (c.cumplido() && c.cuentaParaLogros()) {
            eventos.publishEvent(new PresupuestoCumplido(f.familiaId(), f.hijoId(), f.id(), f.semana()));
        }
        return true;
    }

    private PresupuestoDto dto(Fila f, LocalDate hoy) {
        boolean cerrado = !f.semana().plusWeeks(1).isAfter(hoy);
        Calculo c = calcular(f);
        Boolean cumplido = f.cumplido() != null ? f.cumplido() : cerrado ? Boolean.valueOf(c.cumplido()) : null;
        return new PresupuestoDto(f.id(), f.hijoId(), f.semana(), cerrado, cumplido, c.cuentaParaLogros(),
                c.partidas());
    }

    private Calculo calcular(Fila f) {
        ZoneId zona = calendario.zona(f.familiaId());
        Instant desde = f.semana().atStartOfDay(zona).toInstant();
        Instant hasta = f.semana().plusWeeks(1).atStartOfDay(zona).toInstant();
        Map<Long, Long> gastos = estadisticas.gastosPorCategoria(f.familiaId(), f.hijoId(), desde, hasta);
        Map<Long, Long> limites = partidas(f.id());
        Map<Long, CategoriaDto> categorias = categorias(f.familiaId());

        List<PresupuestoDto.Partida> partidas = new ArrayList<>();
        boolean cumplido = true;
        for (Map.Entry<Long, Long> e : limites.entrySet()) {
            long gastado = Math.max(0, gastos.getOrDefault(e.getKey(), 0L));
            partidas.add(new PresupuestoDto.Partida(categorias.get(e.getKey()), e.getValue(), gastado,
                    porcentaje(gastado, e.getValue())));
            cumplido &= gastado <= e.getValue();
        }
        List<PresupuestoDto.Partida> sinPartida = new ArrayList<>();
        for (Map.Entry<Long, Long> e : gastos.entrySet()) {
            if (!limites.containsKey(e.getKey()) && e.getValue() > 0) {
                sinPartida.add(new PresupuestoDto.Partida(categorias.get(e.getKey()), 0, e.getValue(), 100));
                cumplido = false;
            }
        }
        Comparator<PresupuestoDto.Partida> porNombre = Comparator.comparing(p -> p.categoria().nombre());
        partidas.sort(porNombre);
        sinPartida.sort(porNombre);
        partidas.addAll(sinPartida);

        Instant creado = f.creadoEn().toInstant();
        boolean cuenta = !creado.isAfter(desde) || estadisticas.gastosPorCategoria(f.familiaId(), f.hijoId(),
                desde, creado).values().stream().noneMatch(v -> v > 0);
        return new Calculo(partidas, cumplido, cuenta);
    }

    /** Parte usada de la partida, con un decimal. Sin límite: 100 si se ha gastado algo. */
    static double porcentaje(long gastado, long limite) {
        if (limite == 0) {
            return gastado > 0 ? 100 : 0;
        }
        return Math.round(gastado * 1000.0 / limite) / 10.0;
    }

    private LocalDate lunes(long familiaId, String semana) {
        if ("actual".equals(semana)) {
            return calendario.inicioSemana(familiaId);
        }
        LocalDate dia;
        try {
            dia = LocalDate.parse(semana);
        } catch (DateTimeParseException e) {
            throw ErrorApi.datosInvalidos("La semana se indica con la fecha de su lunes (AAAA-MM-DD) o «actual»");
        }
        if (dia.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw ErrorApi.datosInvalidos("La semana se indica con la fecha de su lunes");
        }
        return dia;
    }

    private Miembro hijo(UsuarioActual u, long hijoId) {
        Miembro m = familia.miembroDeLaFamilia(u, hijoId);
        if (m.getRol() != Rol.HIJO) {
            throw ErrorApi.datosInvalidos("El presupuesto es de los hijos");
        }
        return m;
    }

    private Fila fila(long hijoId, LocalDate semana, boolean bloquear) {
        return jdbc.sql("""
                SELECT id, familia_id, hijo_id, semana, cumplido, creado_en FROM presupuesto
                 WHERE hijo_id = ? AND semana = ?""" + (bloquear ? " FOR UPDATE" : ""))
                .params(hijoId, semana).query((rs, i) -> fila(rs)).optional().orElse(null);
    }

    private static Fila fila(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Fila(rs.getLong("id"), rs.getLong("familia_id"), rs.getLong("hijo_id"),
                rs.getObject("semana", LocalDate.class), rs.getObject("cumplido", Boolean.class),
                rs.getObject("creado_en", OffsetDateTime.class));
    }

    private Map<Long, Long> partidas(long presupuestoId) {
        Map<Long, Long> m = new LinkedHashMap<>();
        jdbc.sql("SELECT categoria_id, limite FROM partida_presupuesto WHERE presupuesto_id = ?")
                .param(presupuestoId)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2)))
                .list().forEach(e -> m.put(e.getKey(), e.getValue()));
        return m;
    }

    private Map<Long, CategoriaDto> categorias(long familiaId) {
        Map<Long, CategoriaDto> m = new HashMap<>();
        jdbc.sql("SELECT id, nombre, icono FROM categoria WHERE familia_id IS NULL OR familia_id = ?")
                .param(familiaId)
                .query((rs, i) -> new CategoriaDto(rs.getLong(1), rs.getString(2), rs.getString(3)))
                .list().forEach(c -> m.put(c.id(), c));
        return m;
    }

}
