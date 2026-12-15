package es.upm.tfg.retos;

/** Evento: un hijo ha superado un reto. Lo escuchan la experiencia y el logro «Reto superado». */
public record RetoSuperado(long familiaId, long hijoId, long retoId, int puntos) {
}
