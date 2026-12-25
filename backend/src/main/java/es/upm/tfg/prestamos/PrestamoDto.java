package es.upm.tfg.prestamos;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Esquema {@code Prestamo}. {@code aDevolver} = cantidad + intereses. */
public record PrestamoDto(long id, long prestatarioId, String prestatario, long prestamistaId, String prestamista,
        long cantidad, long intereses, long aDevolver, LocalDate fechaDevolucion, String motivo, String estado,
        OffsetDateTime creadoEn, OffsetDateTime devueltoEn) {
}
