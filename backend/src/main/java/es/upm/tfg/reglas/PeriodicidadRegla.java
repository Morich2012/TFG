package es.upm.tfg.reglas;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Cada cuánto se liquida una regla periódica (dominio {@code periodicidad} de la base de datos). */
public enum PeriodicidadRegla {
    SEMANAL,
    MENSUAL;

    /** Primer día del periodo que contiene esa fecha: el lunes o el día 1. */
    public LocalDate inicio(LocalDate dia) {
        return this == SEMANAL ? dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) : dia.withDayOfMonth(1);
    }

    public LocalDate siguiente(LocalDate inicio) {
        return this == SEMANAL ? inicio.plusWeeks(1) : inicio.plusMonths(1);
    }

    public LocalDate anterior(LocalDate inicio) {
        return this == SEMANAL ? inicio.minusWeeks(1) : inicio.minusMonths(1);
    }
}
