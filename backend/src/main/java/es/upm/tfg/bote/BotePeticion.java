package es.upm.tfg.bote;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code BoteConfig}: nombre, porcentaje retenido (0 = sin impuesto) y meta opcional. */
public record BotePeticion(@NotBlank @Size(max = 60) String nombre, @NotNull @Min(0) @Max(50) Integer porcentaje,
        @Positive Long meta) {
}
