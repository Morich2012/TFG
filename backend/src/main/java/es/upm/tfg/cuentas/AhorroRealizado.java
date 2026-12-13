package es.upm.tfg.cuentas;

/**
 * Evento AHORRO_REALIZADO: un hijo ha metido monedas en una hucha. Lo escucha la experiencia del
 * ahorro semanal (RF-22) y, en los retos, el de ahorrar una cantidad.
 */
public record AhorroRealizado(long familiaId, long huchaId, long hijoId, long cantidad, long movimientoId) {
}
