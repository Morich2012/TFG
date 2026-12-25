package es.upm.tfg.servicios;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code ServicioPeticion}. */
public record ServicioPeticion(@NotBlank @Size(max = 80) String nombre, @Size(max = 200) String descripcion,
        @NotNull @Positive @Max(1000) Long precio) {
}
