package es.upm.tfg.cuentas;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code HuchaPeticion} (RF-18): para qué ahorra el hijo, cuánto necesita y, si quiere, para cuándo.
 * Con {@code causa} es una hucha solidaria: ahorra para donar (mecánica HUCHA_SOLIDARIA). */
public record HuchaPeticion(
        @NotBlank @Size(max = 60) String nombre,
        @NotNull @Positive Long meta,
        LocalDate fechaObjetivo,
        @Size(min = 1, max = 40) String icono,
        @Size(min = 1, max = 80) String causa) {
}
