package es.upm.tfg.cuentas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Esquema {@code EntregaDonacion}: lo que pone la familia además de lo del hijo (0 si nada). */
public record EntregaDonacionPeticion(@NotNull @PositiveOrZero Long aportacionFamiliaCentimos) {
}
