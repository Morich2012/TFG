package es.upm.tfg.presupuesto;

import java.time.LocalDate;

/**
 * Evento: una semana se ha cerrado dentro del presupuesto, planificado antes de gastar. Lo
 * escuchan la experiencia y los logros «Cuentas claras» y «Planificador» (RF-21, RF-23).
 */
public record PresupuestoCumplido(long familiaId, long hijoId, long presupuestoId, LocalDate semana) {
}
