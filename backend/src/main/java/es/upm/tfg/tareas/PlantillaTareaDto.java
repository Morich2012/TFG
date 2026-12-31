package es.upm.tfg.tareas;

/**
 * Esquema {@code PlantillaTarea} (RF-37). {@code propia}: la ha añadido la familia (V28); si no, es
 * del catálogo, quizá con el nombre y la recompensa que la familia le ha cambiado.
 */
public record PlantillaTareaDto(long id, String titulo, String grupo, String icono, long recompensaSugerida,
        boolean propia) {
}
