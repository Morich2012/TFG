package es.upm.tfg.estadisticas;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Tamaño de cada punto de las gráficas. Cada periodo se nombra por su primer día. */
public enum Agrupacion {
    DIA(30), SEMANA(12), MES(12);

    /** Periodos que se enseñan si no se pide {@code desde}. */
    final int periodosPorDefecto;

    Agrupacion(int periodosPorDefecto) {
        this.periodosPorDefecto = periodosPorDefecto;
    }

    LocalDate inicio(LocalDate dia) {
        return switch (this) {
            case DIA -> dia;
            case SEMANA -> dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MES -> dia.withDayOfMonth(1);
        };
    }

    LocalDate siguiente(LocalDate inicio) {
        return switch (this) {
            case DIA -> inicio.plusDays(1);
            case SEMANA -> inicio.plusWeeks(1);
            case MES -> inicio.plusMonths(1);
        };
    }

    LocalDate anteriores(LocalDate inicio, int periodos) {
        return switch (this) {
            case DIA -> inicio.minusDays(periodos);
            case SEMANA -> inicio.minusWeeks(periodos);
            case MES -> inicio.minusMonths(periodos);
        };
    }
}
