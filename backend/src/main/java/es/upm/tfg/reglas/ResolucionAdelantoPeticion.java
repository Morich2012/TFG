package es.upm.tfg.reglas;

import jakarta.validation.constraints.NotNull;

/** Esquema {@code ResolucionAdelanto}: el adulto lo aprueba o lo rechaza. */
public record ResolucionAdelantoPeticion(@NotNull Boolean aprobado) {
}
