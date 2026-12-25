package es.upm.tfg.bote;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code GastoBote}. */
public record GastoBotePeticion(@NotNull @Positive Long importe, @NotBlank @Size(max = 80) String concepto) {
}
