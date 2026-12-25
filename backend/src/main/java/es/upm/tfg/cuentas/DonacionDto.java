package es.upm.tfg.cuentas;

import java.time.OffsetDateTime;

/**
 * Esquema {@code Donacion}: lo que un hijo dona desde una hucha solidaria. {@code importeCentimos} es
 * lo que pone él; {@code aportacionFamiliaCentimos}, lo que añade la familia al entregarla (null
 * mientras está pendiente).
 */
public record DonacionDto(long id, long hijoId, long huchaId, String causa, long cantidad, long importeCentimos,
        Long aportacionFamiliaCentimos, String estado, OffsetDateTime creadaEn, OffsetDateTime entregadaEn) {
}
