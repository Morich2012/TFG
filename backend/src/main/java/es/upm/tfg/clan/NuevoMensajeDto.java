package es.upm.tfg.clan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code escribirMuro}: el texto (una frase hecha de la app o uno propio). */
public record NuevoMensajeDto(@NotBlank @Size(max = ServicioMuro.LARGO_MAXIMO) String texto) {
}
