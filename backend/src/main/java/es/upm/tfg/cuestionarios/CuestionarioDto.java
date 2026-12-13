package es.upm.tfg.cuestionarios;

import java.util.List;

/** Esquema {@code Cuestionario}: las preguntas sin la opción correcta (RF-44). */
public record CuestionarioDto(String codigo, String titulo, List<Pregunta> preguntas) {

    public record Pregunta(long id, String enunciado, String areaPisa, List<String> opciones) {
    }
}
