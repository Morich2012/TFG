package es.upm.tfg.reglas;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Esquema {@code ReglaPaga} (RF-11). {@code dia} es 1-7 (lunes-domingo) si es semanal y 1-28 si es
 * mensual. {@code porcentajeAhorro} de la paga va directo a {@code huchaDestinoId}. {@code proximaPaga}
 * solo viene en las respuestas.
 */
public record ReglaPagaDto(
        @NotNull @Positive Long cantidad,
        @NotNull PeriodicidadRegla periodicidad,
        @NotNull @Min(1) @Max(28) Integer dia,
        @Min(0) @Max(100) Integer porcentajeAhorro,
        Long huchaDestinoId,
        Boolean activa,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY) LocalDate proximaPaga) {
}
