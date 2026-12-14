package es.upm.tfg.presupuesto;

import java.time.LocalDate;
import java.util.List;

import es.upm.tfg.cuentas.CategoriaDto;

/**
 * Esquema Presupuesto. {@code cumplido} es null mientras la semana está abierta.
 * {@code cuentaParaLogros} es falso si el hijo ya había gastado esa semana cuando hizo el
 * presupuesto: se ve igual, pero no da experiencia.
 */
public record PresupuestoDto(long id, long hijoId, LocalDate semana, boolean cerrado, Boolean cumplido,
        boolean cuentaParaLogros, List<Partida> partidas) {

    /** Una categoría con su límite y lo gastado; las que tienen gasto sin partida salen con límite 0. */
    public record Partida(CategoriaDto categoria, long limite, long gastado, double porcentaje) {
    }
}
