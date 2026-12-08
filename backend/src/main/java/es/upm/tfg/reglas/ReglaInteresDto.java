package es.upm.tfg.reglas;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Esquema {@code ReglaInteres}. {@code tipoPb} va en puntos básicos por periodo: 200 = 2 % cada
 * semana o cada mes. {@code proximaLiquidacion} solo viene en las respuestas: el día en que las
 * huchas cobrarán el interés del periodo en curso.
 */
public record ReglaInteresDto(
        @NotNull @Min(1) @Max(10000) Integer tipoPb,
        @NotNull Modalidad modalidad,
        @NotNull PeriodicidadRegla periodicidad,
        Boolean activa,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY) LocalDate proximaLiquidacion) {
}
