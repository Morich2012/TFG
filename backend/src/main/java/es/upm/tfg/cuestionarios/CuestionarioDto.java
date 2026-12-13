package es.upm.tfg.cuestionarios;

import java.util.List;

/**
 * Esquema {@code Cuestionario}: las preguntas sin la opción correcta (RF-44). {@code tipo} es
 * CONOCIMIENTO o HABITO; en las de hábito las opciones van de la peor costumbre a la mejor.
 */
public record CuestionarioDto(String codigo, String titulo, List<Pregunta> preguntas) {

    public record Pregunta(long id, String enunciado, String areaPisa, String tipo, List<String> opciones) {
    }
}
