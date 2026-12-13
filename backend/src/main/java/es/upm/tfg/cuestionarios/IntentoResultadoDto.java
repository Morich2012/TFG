package es.upm.tfg.cuestionarios;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Esquema {@code IntentoResultado}: aciertos de las preguntas de conocimiento, en total y por área
 * PISA, y puntuación de las de hábito (suma de las opciones elegidas sobre el máximo posible).
 */
public record IntentoResultadoDto(long miembroId, String cuestionario, Momento momento, int aciertos, int total,
        Map<String, Area> porArea, Habitos habitos, OffsetDateTime respondidoEn) {

    public record Area(int aciertos, int total) {
    }

    public record Habitos(int puntos, int maximo) {
    }
}
