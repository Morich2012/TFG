package es.upm.tfg.cuentas;

/**
 * Evento META_CUMPLIDA: una aportación ha llenado la hucha hasta su meta. Lo
 * escuchan la experiencia y el logro «Objetivo cumplido» (RF-22, RF-23).
 */
public record MetaCumplida(long familiaId, long huchaId, long hijoId, long meta) {
}
