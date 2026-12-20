package es.upm.tfg.cuentas;

/**
 * Una hucha bloqueada ha llegado a su fecha sin que el hijo sacara nada (RF-20). {@code movimientoId}
 * es el pago del premio, o {@code null} si el premio era 0.
 */
public record EsperaCumplida(long familiaId, long hijoId, long huchaId, long liquidacionId, Long movimientoId) {
}
