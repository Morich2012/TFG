package es.upm.tfg.tienda;

import java.time.OffsetDateTime;

/** Esquema {@code PagoPendiente}: euros que un adulto debe dar en mano a un hijo (RF-36). */
public record PagoPendienteDto(long id, long hijoId, long importeCentimos, String origen, Long compraId,
        String estado, OffsetDateTime creadoEn, OffsetDateTime pagadoEn) {
}
