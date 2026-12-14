package es.upm.tfg.presupuesto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code definirPresupuesto}: una partida por categoría. */
public record DefinirPresupuestoDto(@NotNull @Size(min = 1, max = 30) List<@Valid @NotNull PartidaNueva> partidas) {

    public record PartidaNueva(@NotNull Long categoriaId, @NotNull @Min(0) Long limite) {
    }
}
