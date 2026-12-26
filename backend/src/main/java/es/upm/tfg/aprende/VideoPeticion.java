package es.upm.tfg.aprende;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Esquema {@code VideoPeticion}: un adulto añade un vídeo de YouTube para su familia (RF-49). El
 * enlace puede ser de youtube.com, youtu.be o shorts. La pregunta es opcional, pero si viene, con
 * la respuesta correcta y dos incorrectas.
 */
public record VideoPeticion(
        @NotBlank @Size(max = 40) String mecanica,
        @NotBlank @Size(max = 300) String enlace,
        @NotBlank @Size(max = 120) String titulo,
        @Size(max = 200) String pregunta,
        @Size(max = 100) String respuestaCorrecta,
        @Size(min = 2, max = 2) List<@NotNull @NotBlank @Size(max = 100) String> respuestasIncorrectas) {
}
