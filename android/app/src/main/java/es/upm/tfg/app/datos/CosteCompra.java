package es.upm.tfg.app.datos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que de verdad cuesta una recompensa, en cosas que un niño entiende: cuántas veces tiene que
 * hacer la tarea que más hace para pagarla y cuántas semanas más tarde llenaría su hucha si se la
 * compra (coste de oportunidad). Java puro, sin Android, para probarla.
 */
public final class CosteCompra {

    private CosteCompra() {
    }

    /** Una tarea con lo que paga la última vez que se la aprobaron. */
    public static final class Tarea {
        public final String titulo;
        public final long paga;

        Tarea(String titulo, long paga) {
            this.titulo = titulo;
            this.paga = paga;
        }
    }

    /**
     * La tarea que más veces le han aprobado (con lo que pagó la más reciente); a igualdad, la que
     * tiene la aprobación más reciente. null si no hay ninguna con pago.
     */
    public static Tarea tareaHabitual(List<Dto.Asignacion> aprobadas) {
        Map<Long, Integer> veces = new HashMap<>();
        Map<Long, Dto.Asignacion> ultima = new HashMap<>();
        if (aprobadas == null) {
            return null;
        }
        for (Dto.Asignacion a : aprobadas) {
            if (a.recompensa <= 0) {
                continue;
            }
            veces.merge(a.tareaId, 1, Integer::sum);
            Dto.Asignacion u = ultima.get(a.tareaId);
            if (u == null || (a.fecha != null && (u.fecha == null || a.fecha.compareTo(u.fecha) > 0))) {
                ultima.put(a.tareaId, a);
            }
        }
        Dto.Asignacion mejor = null;
        for (Dto.Asignacion a : ultima.values()) {
            if (mejor == null) {
                mejor = a;
                continue;
            }
            int va = veces.get(a.tareaId);
            int vm = veces.get(mejor.tareaId);
            if (va > vm || (va == vm && a.fecha != null && (mejor.fecha == null || a.fecha.compareTo(mejor.fecha) > 0))) {
                mejor = a;
            }
        }
        return mejor == null ? null : new Tarea(mejor.titulo, mejor.recompensa);
    }

    /** Cuántas veces hay que hacer una tarea que paga {@code paga} para reunir {@code precio}. */
    public static long veces(long precio, long paga) {
        return paga <= 0 ? -1 : (precio + paga - 1) / paga;
    }

    /**
     * Semanas que tardaría de más en llenar la hucha si gasta {@code precio} en vez de guardarlo, a su
     * ritmo de ahorro; -1 si no tiene ritmo (no se puede decir).
     */
    public static int semanasDeRetraso(long precio, double ritmoSemanal) {
        if (ritmoSemanal <= 0) {
            return -1;
        }
        return (int) Math.ceil(precio / ritmoSemanal);
    }
}
