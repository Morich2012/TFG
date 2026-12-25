package es.upm.tfg.servicios;

import java.time.OffsetDateTime;

/** Esquema {@code Servicio}: lo que un hijo ofrece y por cuánto. {@code vecesPagado}: cuántas veces se lo han pagado. */
public record ServicioDto(long id, long hijoId, String nombre, String descripcion, long precio, OffsetDateTime creadoEn,
        int vecesPagado) {
}
