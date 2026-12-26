package es.upm.tfg.aprende;

import jakarta.validation.constraints.NotNull;

/** Esquema {@code OcultoPeticion}: ocultar (o volver a enseñar) un vídeo a la familia (RF-50). */
public record OcultoPeticion(@NotNull Boolean oculto) {
}
