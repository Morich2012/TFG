package es.upm.tfg.app.datos;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Reglas del presupuesto semanal que la app usa para avisar (RF-21): qué pasaría con la partida si
 * el hijo compra algo. El presupuesto no bloquea compras; avisa antes, al pasar del 80 % y del 100 %.
 *
 * <p>No depende de Android, para probarlo en la JVM.</p>
 */
public final class Presupuestos {

    /** A partir de este porcentaje de una partida se avisa de que queda poco. */
    public static final int AVISO_PORCENTAJE = 80;

    public enum Aviso {
        /** Sin presupuesto, semana cerrada o con margen de sobra. */
        NINGUNO,
        /** La compra deja la partida en el 80 % o más, sin pasarse. */
        QUEDA_POCO,
        /** La compra pasa del límite de la partida. */
        SE_PASA,
        /** La categoría no tiene partida: cualquier compra saca al hijo del presupuesto. */
        SIN_PARTIDA
    }

    private Presupuestos() {
    }

    /** Qué le pasaría a su presupuesto si compra algo de {@code categoriaId} por {@code precio}. */
    public static Aviso alComprar(Dto.Presupuesto p, long categoriaId, long precio) {
        if (p == null || p.cerrado || precio <= 0) {
            return Aviso.NINGUNO;
        }
        Dto.PartidaPresupuesto partida = partida(p, categoriaId);
        if (partida == null) {
            return Aviso.SIN_PARTIDA;
        }
        long tras = partida.gastado + precio;
        if (tras > partida.limite) {
            return Aviso.SE_PASA;
        }
        if (tras * 100 >= (long) AVISO_PORCENTAJE * partida.limite) {
            return Aviso.QUEDA_POCO;
        }
        return Aviso.NINGUNO;
    }

    /** La partida de una categoría, o null si no tiene. */
    public static Dto.PartidaPresupuesto partida(Dto.Presupuesto p, long categoriaId) {
        for (Dto.PartidaPresupuesto x : p.partidas) {
            if (x.categoria != null && x.categoria.id == categoriaId) {
                return x;
            }
        }
        return null;
    }

    /** Porcentaje usado de una partida para la barra, entre 0 y 100. */
    public static int barra(Dto.PartidaPresupuesto x) {
        if (x.limite == 0) {
            return x.gastado > 0 ? 100 : 0;
        }
        return (int) Math.min(100, x.gastado * 100 / x.limite);
    }

    /** Lo que suman los límites: cuánto piensa gastar en la semana. */
    public static long total(Dto.Presupuesto p) {
        long total = 0;
        for (Dto.PartidaPresupuesto x : p.partidas) {
            total += x.limite;
        }
        return total;
    }

    public static LocalDate lunes(LocalDate dia) {
        return dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
