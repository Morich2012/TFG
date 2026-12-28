package es.upm.tfg.felicitaciones;

import java.time.OffsetDateTime;

/**
 * Esquema Felicitacion. {@code motivo} es null si se felicitó sin motivo; {@code leidaEn} es null
 * mientras el hijo no la ha leído.
 */
public record FelicitacionDto(long id, long hijoId, long autorId, String autorNombre, String texto, String motivo,
        OffsetDateTime creadaEn, OffsetDateTime leidaEn) {
}
