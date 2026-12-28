package es.upm.tfg.estadisticas;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.CategoriaDto;
import es.upm.tfg.estadisticas.Apunte.Lado;
import es.upm.tfg.estadisticas.EstadisticasDto.GastoCategoria;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Datos de las gráficas de saldo, ingresos, gastos, ahorro e interés de un hijo (RF-26, CU-28). */
@Service
@Transactional(readOnly = true)
public class ServicioEstadisticas {

    /** Como mucho un año de días: una gráfica con más puntos no se lee. */
    static final int MAXIMO_PERIODOS = 366;

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final CalendarioFamilia calendario;

    public ServicioEstadisticas(JdbcClient jdbc, ServicioFamilia familia, CalendarioFamilia calendario) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.calendario = calendario;
    }

    /** Un hijo solo ve las suyas; un adulto, las de cualquier hijo. */
    public EstadisticasDto obtener(UsuarioActual u, long miembroId, LocalDate desde, LocalDate hasta,
            Agrupacion agrupacion) {
        if (!u.esAdulto() && miembroId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        Miembro m = familia.miembroDeLaFamilia(u, miembroId);
        if (m.getRol().esAdulto()) {
            throw ErrorApi.datosInvalidos("Las estadísticas son de los hijos");
        }
        LocalDate fin = hasta != null ? hasta : calendario.hoy(u.familiaId());
        LocalDate inicio = agrupacion.inicio(desde != null ? desde
                : agrupacion.anteriores(agrupacion.inicio(fin), agrupacion.periodosPorDefecto - 1));
        if (inicio.isAfter(fin)) {
            throw ErrorApi.datosInvalidos("«desde» no puede ser posterior a «hasta»");
        }
        ZoneId zona = calendario.zona(u.familiaId());
        List<LocalDate> periodos = new ArrayList<>();
        List<Instant> finales = new ArrayList<>();
        for (LocalDate p = inicio; !p.isAfter(fin); p = agrupacion.siguiente(p)) {
            if (periodos.size() == MAXIMO_PERIODOS) {
                throw ErrorApi.datosInvalidos("Demasiados periodos: como mucho " + MAXIMO_PERIODOS
                        + "; acorta el intervalo o agrupa por semana o mes");
            }
            periodos.add(p);
            LocalDate siguiente = agrupacion.siguiente(p);
            finales.add((siguiente.isAfter(fin) ? fin.plusDays(1) : siguiente).atStartOfDay(zona).toInstant());
        }
        Instant desdeInstante = inicio.atStartOfDay(zona).toInstant();
        Instant hastaInstante = finales.getLast();

        Map<String, Object> saldo = jdbc.sql("""
                SELECT coalesce(sum(CASE WHEN cd.titular_id = :hijo AND cd.tipo = 'MONEDERO' THEN m.cantidad END), 0)
                     - coalesce(sum(CASE WHEN co.titular_id = :hijo AND co.tipo = 'MONEDERO' THEN m.cantidad END), 0)
                       AS monedero,
                       coalesce(sum(CASE WHEN cd.titular_id = :hijo AND cd.tipo = 'HUCHA' THEN m.cantidad END), 0)
                     - coalesce(sum(CASE WHEN co.titular_id = :hijo AND co.tipo = 'HUCHA' THEN m.cantidad END), 0)
                       AS huchas
                  FROM movimiento m
                  JOIN cuenta co ON co.id = m.cuenta_origen_id
                  JOIN cuenta cd ON cd.id = m.cuenta_destino_id
                 WHERE m.familia_id = :familia AND m.creado_en < :desde
                   AND (co.titular_id = :hijo OR cd.titular_id = :hijo)""")
                .param("hijo", miembroId).param("familia", u.familiaId())
                .param("desde", Timestamp.from(desdeInstante))
                .query().singleRow();
        List<Apunte> apuntes = apuntes(u.familiaId(), miembroId, desdeInstante, hastaInstante);

        CalculoEstadisticas.Resultado r = CalculoEstadisticas.calcular(periodos, finales,
                ((Number) saldo.get("monedero")).longValue(), ((Number) saldo.get("huchas")).longValue(), apuntes);
        Map<Long, CategoriaDto> categorias = categorias(u.familiaId());
        // Lo que tiene categoría va por categoría; lo demás, por su origen (nunca «sin categoría»).
        List<GastoCategoria> gastos = java.util.stream.Stream.concat(
                        r.gastos().entrySet().stream().filter(e -> e.getKey() != null)
                                .map(e -> new GastoCategoria(categorias.get(e.getKey()), null, e.getValue())),
                        r.sinCategoria().entrySet().stream()
                                .map(e -> new GastoCategoria(null, e.getKey(), e.getValue())))
                .sorted(Comparator.comparingLong(GastoCategoria::total).reversed())
                .toList();
        return new EstadisticasDto(inicio, fin, agrupacion, r.serie(), r.ingresos(), gastos, r.interes(),
                r.tasaAhorro());
    }

    /**
     * Lo gastado por un hijo en cada categoría entre dos instantes, con las mismas reglas que la
     * gráfica (las devoluciones restan, las correcciones anulan el original). No incluye lo que sale
     * sin categoría (un ajuste, una transferencia). Lo usa el presupuesto semanal.
     */
    public Map<Long, Long> gastosPorCategoria(long familiaId, long hijoId, Instant desde, Instant hasta) {
        Map<Long, Long> gastos = new HashMap<>(totales(familiaId, hijoId, desde, hasta).gastosPorCategoria());
        gastos.remove(null);
        return gastos;
    }

    /** Ingresos y gastos de un hijo entre dos instantes: lo que usan los retos. */
    public record Totales(long ingresos, long gastos, Map<Long, Long> gastosPorCategoria) {
    }

    /**
     * Total ingresado y gastado entre dos instantes (sin contar lo que se mueve entre sus propias
     * cuentas) y el gasto de cada categoría, con la clave {@code null} para lo que sale sin categoría.
     */
    public Totales totales(long familiaId, long hijoId, Instant desde, Instant hasta) {
        CalculoEstadisticas.Resultado r = CalculoEstadisticas.calcular(List.of(LocalDate.EPOCH), List.of(hasta), 0, 0,
                apuntes(familiaId, hijoId, desde, hasta));
        return new Totales(r.ingresos().values().stream().mapToLong(Long::longValue).sum(),
                r.gastos().values().stream().mapToLong(Long::longValue).sum(), r.gastos());
    }

    private List<Apunte> apuntes(long familiaId, long hijoId, Instant desde, Instant hasta) {
        return jdbc.sql("""
                SELECT m.creado_en, m.cantidad, m.tipo, m.categoria_id,
                       CASE WHEN co.titular_id = :hijo THEN co.tipo ELSE 'FUERA' END AS origen,
                       CASE WHEN cd.titular_id = :hijo THEN cd.tipo ELSE 'FUERA' END AS destino,
                       o.tipo AS tipo_corregido, o.categoria_id AS categoria_corregida
                  FROM movimiento m
                  JOIN cuenta co ON co.id = m.cuenta_origen_id
                  JOIN cuenta cd ON cd.id = m.cuenta_destino_id
                  LEFT JOIN movimiento o ON o.id = m.corrige_a_id
                 WHERE m.familia_id = :familia AND m.creado_en >= :desde AND m.creado_en < :hasta
                   AND (co.titular_id = :hijo OR cd.titular_id = :hijo)
                 ORDER BY m.creado_en, m.id""")
                .param("hijo", hijoId).param("familia", familiaId)
                .param("desde", Timestamp.from(desde)).param("hasta", Timestamp.from(hasta))
                .query(ServicioEstadisticas::apunte).list();
    }

    private Map<Long, CategoriaDto> categorias(long familiaId) {
        Map<Long, CategoriaDto> m = new HashMap<>();
        jdbc.sql("SELECT id, nombre, icono FROM categoria WHERE familia_id IS NULL OR familia_id = ?")
                .param(familiaId)
                .query((rs, i) -> new CategoriaDto(rs.getLong(1), rs.getString(2), rs.getString(3)))
                .list().forEach(c -> m.put(c.id(), c));
        return m;
    }

    private static Apunte apunte(ResultSet rs, int i) throws SQLException {
        return new Apunte(rs.getTimestamp("creado_en").toInstant(), rs.getLong("cantidad"),
                Lado.valueOf(rs.getString("origen")), Lado.valueOf(rs.getString("destino")), rs.getString("tipo"),
                rs.getObject("categoria_id", Long.class), rs.getString("tipo_corregido"),
                rs.getObject("categoria_corregida", Long.class));
    }
}
