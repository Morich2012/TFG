package es.upm.tfg.aprende;

import java.util.List;

/**
 * Esquema {@code Video}. {@code propio}: lo ha añadido la familia (si no, es del catálogo de la
 * app). {@code recomendado}, {@code visto} y {@code acertado} son del hijo que lo ve (o del que pide
 * el adulto con {@code hijoId}). La respuesta correcta no viaja nunca.
 */
public record VideoDto(long id, String mecanica, String mecanicaNombre, String concepto, String youtubeId,
        String titulo, String canal, boolean propio, boolean oculto, boolean recomendado, Pregunta pregunta,
        boolean visto, boolean acertado) {

    /** La pregunta del vídeo, con las tres respuestas en orden alfabético. */
    public record Pregunta(String enunciado, List<String> respuestas) {
    }
}
