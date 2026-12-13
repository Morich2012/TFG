package es.upm.tfg.reglas;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Esquema {@code ReglaInflacion} (RF-17): {@code tipoMensualPb} en puntos básicos, 100 = 1 % al mes.
 * {@code proximaSubida} solo viene en las respuestas.
 */
public record ReglaInflacionDto(
        @NotNull @Min(1) @Max(2000) Integer tipoMensualPb,
        Boolean activa,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY) LocalDate proximaSubida) {
}
