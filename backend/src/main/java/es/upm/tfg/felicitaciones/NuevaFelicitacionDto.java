package es.upm.tfg.felicitaciones;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code felicitar}: una frase hecha de la app o un texto propio y, si se sabe, el motivo
 * («Has llenado tu hucha «Bici»»).
 */
public record NuevaFelicitacionDto(@NotBlank @Size(max = ServicioFelicitaciones.LARGO_MAXIMO) String texto,
        @Size(max = ServicioFelicitaciones.LARGO_MAXIMO) String motivo) {
}
