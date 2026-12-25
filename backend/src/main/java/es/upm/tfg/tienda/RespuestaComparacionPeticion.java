package es.upm.tfg.tienda;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Esquema {@code RespuestaComparacion}. */
public record RespuestaComparacionPeticion(@NotNull @Pattern(regexp = "A|B") String respuesta) {
}
