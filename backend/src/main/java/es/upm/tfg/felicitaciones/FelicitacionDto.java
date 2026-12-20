package es.upm.tfg.felicitaciones;

import java.time.OffsetDateTime;

/** Esquema Felicitacion. {@code leidaEn} es null mientras el hijo no la ha leído. */
public record FelicitacionDto(long id, long hijoId, long autorId, String autorNombre, String texto,
        OffsetDateTime creadaEn, OffsetDateTime leidaEn) {
}
