package es.upm.tfg.cuentas;

/** Evento: un hijo ha donado desde una hucha solidaria. Lo escucha el logro «Corazón solidario». */
public record DonacionRealizada(long familiaId, long hijoId, long donacionId) {
}
