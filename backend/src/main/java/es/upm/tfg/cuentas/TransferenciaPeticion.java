package es.upm.tfg.cuentas;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code TransferenciaPeticion} (RF-13): a qué hermano, cuánto y para qué. */
public record TransferenciaPeticion(@NotNull Long destinatarioId, @NotNull @Positive Long cantidad,
        @NotBlank @Size(max = 140) String concepto) {
}
