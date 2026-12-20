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
