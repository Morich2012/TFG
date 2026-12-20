package es.upm.tfg.app.datos;

import java.time.LocalDate;
import java.util.List;

/**
 * Lo que la ardilla cuenta en el inicio del hijo: qué hucha tiene más cerca de su meta y cuánto
 * tardaría en llenarla. Sin Android, para poder probarlo.
 */
public final class Consejos {

    private Consejos() {
    }

    /**
     * La hucha con meta aún sin cumplir que va más avanzada (en proporción). Si dos van igual, la que
     * menos monedas necesita. null si no hay ninguna.
     */
    public static Dto.Cuenta huchaMasCercana(List<Dto.Cuenta> huchas) {
        Dto.Cuenta mejor = null;
        for (Dto.Cuenta c : huchas) {
            if (c.meta == null || c.meta <= 0 || c.saldo >= c.meta) {
                continue;
            }
            if (mejor == null || mejorQue(c, mejor)) {
                mejor = c;
            }
        }
        return mejor;
    }

    private static boolean mejorQue(Dto.Cuenta a, Dto.Cuenta b) {
        // a.saldo / a.meta > b.saldo / b.meta, sin decimales
        long izquierda = a.saldo * b.meta;
        long derecha = b.saldo * a.meta;
        return izquierda > derecha || izquierda == derecha && falta(a) < falta(b);
    }

    public static long falta(Dto.Cuenta c) {
        return c.meta == null ? 0 : Math.max(0, c.meta - c.saldo);
    }

    /** Porcentaje entero de la meta (0-100). */
    public static int porcentaje(Dto.Cuenta c) {
        if (c.meta == null || c.meta <= 0) {
            return 0;
        }
        return (int) Math.min(100, c.saldo * 100 / c.meta);
    }

    /** Semanas para juntar {@code falta} guardando {@code porSemana} cada semana (redondeo hacia arriba). */
    public static long semanasHasta(long falta, long porSemana) {
        if (falta <= 0) {
            return 0;
        }
        if (porSemana <= 0) {
            throw new IllegalArgumentException("porSemana debe ser positivo");
        }
        return (falta + porSemana - 1) / porSemana;
    }

    /** Qué consejo general toca hoy: cambia cada día y es el mismo durante todo el día. */
    public static int delDia(LocalDate hoy, int cuantos) {
        return Math.floorMod(hoy.getDayOfYear() + hoy.getYear(), cuantos);
    }
}
