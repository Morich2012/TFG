package es.upm.tfg.estadisticas;

import es.upm.tfg.cuentas.CategoriaDto;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Esquema {@code Estadisticas} (RF-26): los datos de las gráficas de un hijo. */
public record EstadisticasDto(LocalDate desde, LocalDate hasta, Agrupacion agrupacion, List<PuntoSaldo> serieSaldo,
        Map<String, Long> ingresosPorTipo, List<GastoCategoria> gastosPorCategoria, long interesGenerado,
        double tasaAhorro) {

    /** Saldo del monedero y de todas las huchas al final del periodo que empieza en {@code periodo}. */
    public record PuntoSaldo(LocalDate periodo, long monedero, long huchas) {
    }

    /**
     * Lo gastado en una categoría o, en lo que sale sin categoría, en un origen: {@code categoria} es
     * {@code null} y {@code origen} dice el tipo de movimiento (TRANSFERENCIA, DONACION, IMPUESTO...),
     * para que la app lo nombre («Bellotas enviadas a tus hermanos») en vez de «Sin categoría».
     */
    public record GastoCategoria(CategoriaDto categoria, String origen, long total) {
    }
}
