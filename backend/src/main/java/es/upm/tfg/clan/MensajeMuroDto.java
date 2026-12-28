package es.upm.tfg.clan;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Esquema {@code MensajeMuro}: un mensaje de un miembro ({@code tipo} MENSAJE, con {@code texto}) o un
 * aviso automático (LOGRO con {@code logroCodigo} y {@code logroNombre}; APORTACION con
 * {@code cantidad}; MEGAHUCHA_LLENA). {@code reacciones} cuenta cada emoji; {@code miReaccion} es la
 * del que pregunta (o null) y {@code puedoBorrar} dice si puede borrarlo.
 */
public record MensajeMuroDto(long id, String tipo, long autorId, String autorNombre, String autorAvatar, String texto,
        String logroCodigo, String logroNombre, Long cantidad, OffsetDateTime creadoEn, Map<String, Integer> reacciones,
        String miReaccion, boolean puedoBorrar) {
}
