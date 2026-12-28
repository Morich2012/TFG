package es.upm.tfg.clan;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Esquema {@code AportacionMegahucha}: cuántas bellotas pone desde su monedero. */
public record AportacionPeticion(@NotNull @Positive @Max(100000) Long cantidad) {
}
