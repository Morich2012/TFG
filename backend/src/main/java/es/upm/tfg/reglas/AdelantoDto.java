package es.upm.tfg.reglas;

import java.time.OffsetDateTime;

/**
 * Esquema {@code Adelanto}: parte de la próxima paga que el hijo pide ahora. {@code aDevolver} es lo
 * que se descontará de esa paga: lo adelantado más la comisión.
 */
public record AdelantoDto(long id, long hijoId, long cantidad, long comision, long aDevolver, String estado,
        OffsetDateTime creadoEn, OffsetDateTime resueltoEn, OffsetDateTime devueltoEn) {
}
