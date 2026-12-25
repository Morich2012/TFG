package es.upm.tfg.prestamos;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code PrestamoPeticion}: el hijo que lo pide es el prestatario. */
public record PrestamoPeticion(@NotNull @Positive Long prestamistaId, @NotNull @Min(1) @Max(1000) Long cantidad,
        @NotNull @Min(0) Long intereses, @NotNull LocalDate fechaDevolucion, @Size(max = 80) String motivo) {
}
