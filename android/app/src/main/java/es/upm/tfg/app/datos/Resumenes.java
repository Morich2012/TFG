package es.upm.tfg.app.datos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cuentas que hace el inicio del adulto para la tarjeta de cada hijo: cuánto tiene en el monedero,
 * cuánto en sus huchas y qué reto tiene esta semana. Sin Android, para probarlo con JUnit.
 */
public final class Resumenes {

    private Resumenes() {
    }

    /** Saldo del monedero de cada hijo, por su id. */
    public static Map<Long, Long> monederos(List<Dto.Cuenta> cuentas) {
        return sumar(cuentas, "MONEDERO");
    }

    /** Lo que tiene cada hijo entre todas sus huchas, por su id. */
    public static Map<Long, Long> enHuchas(List<Dto.Cuenta> cuentas) {
        return sumar(cuentas, "HUCHA");
    }

    /**
     * La hucha que se enseña en la tarjeta del hijo: entre las que tienen meta y aún no la han
     * alcanzado, la que va más avanzada; si no hay, la más avanzada de todas con meta; null si no tiene
     * ninguna con meta.
     */
    public static Dto.Cuenta huchaDestacada(List<Dto.Cuenta> cuentas, long hijoId) {
        Dto.Cuenta sinLlenar = null;
        Dto.Cuenta cualquiera = null;
        for (Dto.Cuenta c : cuentas) {
            if (!"HUCHA".equals(c.tipo) || c.titularId == null || c.titularId != hijoId || c.meta == null || c.meta <= 0) {
                continue;
            }
            if (cualquiera == null || avance(c) > avance(cualquiera)) {
                cualquiera = c;
            }
            if (c.saldo < c.meta && (sinLlenar == null || avance(c) > avance(sinLlenar))) {
                sinLlenar = c;
            }
        }
        return sinLlenar != null ? sinLlenar : cualquiera;
    }

    /** 0-100: cuánto lleva de su meta (100 si ya la ha alcanzado o pasado). */
    public static int porcentaje(Dto.Cuenta hucha) {
        return hucha.meta == null || hucha.meta <= 0 ? 0 : (int) Math.min(100, hucha.saldo * 100 / hucha.meta);
    }

    private static double avance(Dto.Cuenta c) {
        return c.saldo / (double) c.meta;
    }

    /**
     * Las tareas de hoy de un hijo: {hechas, total}. Cuentan como hechas las entregadas (a la espera
     * de revisión) y las ya aprobadas; las caducadas siguen contando en el total.
     */
    public static int[] hoy(List<Dto.Asignacion> deHoy, long hijoId) {
        int hechas = 0;
        int total = 0;
        for (Dto.Asignacion a : deHoy) {
            if (a.hijoId != hijoId) {
                continue;
            }
            total++;
            if ("HECHA".equals(a.estado) || "APROBADA".equals(a.estado)) {
                hechas++;
            }
        }
        return new int[] {hechas, total};
    }

    /** Cuántas tareas de un hijo esperan que un adulto las revise. */
    public static int porRevisar(List<Dto.Asignacion> entregadas, long hijoId) {
        int n = 0;
        for (Dto.Asignacion a : entregadas) {
            if (a.hijoId == hijoId && "HECHA".equals(a.estado)) {
                n++;
            }
        }
        return n;
    }

    private static Map<Long, Long> sumar(List<Dto.Cuenta> cuentas, String tipo) {
        Map<Long, Long> suma = new HashMap<>();
        for (Dto.Cuenta c : cuentas) {
            if (tipo.equals(c.tipo) && c.titularId != null) {
                suma.merge(c.titularId, c.saldo, Long::sum);
            }
        }
        return suma;
    }

    /**
     * El reto que se enseña en la tarjeta del hijo: el que está en marcha (aceptado) y, si no hay,
     * el que espera respuesta (propuesto). Si hay varios, el de la semana más reciente. null si ninguno.
     */
    public static Dto.Reto retoActual(List<Dto.Reto> retos, long hijoId) {
        Dto.Reto elegido = null;
        for (Dto.Reto r : retos) {
            if (r.hijoId != hijoId || !"ACEPTADO".equals(r.estado) && !"PROPUESTO".equals(r.estado)) {
                continue;
            }
            if (elegido == null || prioridad(r) > prioridad(elegido)
                    || prioridad(r) == prioridad(elegido) && semana(r).compareTo(semana(elegido)) > 0) {
                elegido = r;
            }
        }
        return elegido;
    }

    private static int prioridad(Dto.Reto r) {
        return "ACEPTADO".equals(r.estado) ? 1 : 0;
    }

    private static String semana(Dto.Reto r) {
        return r.semana == null ? "" : r.semana;
    }
}
