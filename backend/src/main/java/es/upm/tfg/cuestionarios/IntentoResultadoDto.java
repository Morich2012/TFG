package es.upm.tfg.cuestionarios;

import java.time.OffsetDateTime;
import java.util.Map;

/** Esquema {@code IntentoResultado}: aciertos en total y por área PISA. */
public record IntentoResultadoDto(long miembroId, String cuestionario, Momento momento, int aciertos, int total,
        Map<String, Area> porArea, OffsetDateTime respondidoEn) {

    public record Area(int aciertos, int total) {
    }
}
