package es.upm.tfg.reglas;

/**
 * Evento INTERES_LIQUIDADO: una hucha ha cobrado su interés del periodo. Lo
 * escuchan los logros «Mi dinero trabaja» y «Diez de regalo» (RF-23).
 */
public record InteresLiquidado(long familiaId, long huchaId, long hijoId, long interes, long movimientoId) {
}
