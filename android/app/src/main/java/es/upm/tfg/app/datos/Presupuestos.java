package es.upm.tfg.app.datos;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    /**
     * Lo que puede repartir cada semana: la paga menos la parte que va sola a la hucha; si es mensual,
     * su parte de una semana (12 meses / 52 semanas). 0 sin paga activa.
     */
    public static long pagaSemanal(Dto.ReglaPaga paga) {
        if (paga == null || Boolean.FALSE.equals(paga.activa) || paga.cantidad <= 0) {
            return 0;
        }
        int ahorro = paga.porcentajeAhorro == null ? 0 : paga.porcentajeAhorro;
        long libre = paga.cantidad * (100 - ahorro) / 100;
        return "MENSUAL".equals(paga.periodicidad) ? Math.round(libre * 12 / 52.0) : libre;
    }

    /** Qué le dice la ardilla mientras reparte (de más a menos importante). */
    public enum TipoConsejo {
        /** Aún no ha puesto nada en ningún sobre. */
        NADA,
        /** Reparte más de lo que tiene; {@code cantidad} = lo que se pasa. */
        MAS_DE_LO_QUE_TIENE,
        /** La semana pasada gastó en {@code categoria} y ahora le deja 0. */
        OLVIDA,
        /** Le sobran {@code cantidad} sin repartir, que irán al ahorro. */
        SOBRA,
        /** Lo ha repartido todo justo. */
        JUSTO
    }

    public static final class Consejo {
        public final TipoConsejo tipo;
        public final long cantidad;
        public final Dto.Categoria categoria;

        Consejo(TipoConsejo tipo, long cantidad, Dto.Categoria categoria) {
            this.tipo = tipo;
            this.cantidad = cantidad;
            this.categoria = categoria;
        }
    }

    /**
     * El consejo para el reparto: {@code limites} por id de categoría, {@code base} lo que tiene para
     * repartir (0 si no se sabe; entonces no se habla de sobras ni de pasarse) y la semana pasada.
     */
    public static Consejo consejo(long base, Map<Long, Long> limites, Dto.Presupuesto pasada) {
        long repartido = 0;
        for (long l : limites.values()) {
            repartido += l;
        }
        if (repartido == 0) {
            return new Consejo(TipoConsejo.NADA, 0, null);
        }
        if (base > 0 && repartido > base) {
            return new Consejo(TipoConsejo.MAS_DE_LO_QUE_TIENE, repartido - base, null);
        }
        if (pasada != null) {
            Dto.PartidaPresupuesto olvidada = null;
            for (Dto.PartidaPresupuesto x : pasada.partidas) {
                Long ahora = x.categoria == null ? null : limites.get(x.categoria.id);
                if (x.gastado > 0 && (ahora == null || ahora == 0) && (olvidada == null || x.gastado > olvidada.gastado)) {
                    olvidada = x;
                }
            }
            if (olvidada != null) {
                return new Consejo(TipoConsejo.OLVIDA, olvidada.gastado, olvidada.categoria);
            }
        }
        if (base > repartido) {
            return new Consejo(TipoConsejo.SOBRA, base - repartido, null);
        }
        return new Consejo(TipoConsejo.JUSTO, 0, null);
    }

    /** Cómo le fue una semana cerrada: qué sobres cumplió y en cuáles se pasó (con cuánto). */
    public static final class Resumen {
        public final List<String> cumplidos = new ArrayList<>();
        public final List<Dto.PartidaPresupuesto> pasados = new ArrayList<>();
    }

    public static Resumen resumen(Dto.Presupuesto p) {
        Resumen r = new Resumen();
        for (Dto.PartidaPresupuesto x : p.partidas) {
            if (x.gastado > x.limite) {
                r.pasados.add(x);
            } else if (x.limite > 0 && x.categoria != null) {
                r.cumplidos.add(x.categoria.nombre);
            }
        }
        r.pasados.sort((a, b) -> Long.compare(b.gastado - b.limite, a.gastado - a.limite));
        return r;
    }

    /** Lo gastado en todos los sobres. */
    public static long gastado(Dto.Presupuesto p) {
        long total = 0;
        for (Dto.PartidaPresupuesto x : p.partidas) {
            total += x.gastado;
        }
        return total;
    }

    /** Días que quedan de la semana contando hoy (el domingo, 1). */
    public static int diasQuedan(LocalDate hoy) {
        return 8 - hoy.getDayOfWeek().getValue();
    }

    public static LocalDate lunes(LocalDate dia) {
        return dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
