package es.upm.tfg.aprende;

import jakarta.validation.constraints.Size;

/** Esquema {@code VisualizacionPeticion}: el hijo ha visto el vídeo y, si tiene pregunta, responde. */
public record VisualizacionPeticion(@Size(max = 100) String respuesta) {
}
