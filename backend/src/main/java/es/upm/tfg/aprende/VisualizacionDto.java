package es.upm.tfg.aprende;

/**
 * Esquema {@code Visualizacion}. {@code acertada} es true si ha acertado la pregunta (o si el vídeo
 * no tiene). {@code puntos}: experiencia ganada ahora (solo el primer acierto de cada vídeo).
 * {@code tareasEntregadas}: tareas de ver este vídeo que se han entregado solas.
 */
public record VisualizacionDto(long videoId, boolean acertada, int intentos, int puntos, int tareasEntregadas) {
}
