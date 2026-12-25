package es.upm.tfg.servicios;

/** Evento: un adulto ha pagado un servicio de un hijo. Lo escucha el logro «Mi primer negocio». */
public record ServicioPagado(long familiaId, long hijoId, long contratoId, long precio) {
}
