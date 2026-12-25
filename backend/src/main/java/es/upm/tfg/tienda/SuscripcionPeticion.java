package es.upm.tfg.tienda;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Esquema {@code SuscripcionPeticion}. */
public record SuscripcionPeticion(@NotNull @Positive Long recompensaId) {
}
