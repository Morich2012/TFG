package es.upm.tfg.tienda;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Esquema {@code EstadoSuscripcion}: ACTIVA para reactivar una pausada, CANCELADA para darse de baja. */
public record EstadoSuscripcionPeticion(@NotNull @Pattern(regexp = "ACTIVA|CANCELADA") String estado) {
}
