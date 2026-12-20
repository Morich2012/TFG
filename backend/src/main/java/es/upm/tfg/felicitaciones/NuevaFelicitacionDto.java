package es.upm.tfg.felicitaciones;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code felicitar}: una frase hecha de la app o un texto propio. */
public record NuevaFelicitacionDto(@NotBlank @Size(max = ServicioFelicitaciones.LARGO_MAXIMO) String texto) {
}
