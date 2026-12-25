package es.upm.tfg.tienda;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Esquema {@code DeseoPeticion}: qué recompensa apunta el hijo en su lista. */
public record DeseoPeticion(@NotNull @Positive Long recompensaId) {
}
