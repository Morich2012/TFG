package es.upm.tfg.clan;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code MegahuchaConfig}: nombre y meta de la megahucha. */
public record MegahuchaPeticion(@NotBlank @Size(max = 60) String nombre, @NotNull @Positive @Max(100000) Long meta) {
}
