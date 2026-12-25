package es.upm.tfg.servicios;

import java.time.OffsetDateTime;

/** Esquema {@code Contrato}: un servicio contratado. estado: CONTRATADO, HECHO, PAGADO o CANCELADO. */
public record ContratoDto(long id, long servicioId, String nombreServicio, long hijoId, long precio, String estado,
        OffsetDateTime contratadoEn, OffsetDateTime hechoEn, OffsetDateTime resueltoEn) {
}
