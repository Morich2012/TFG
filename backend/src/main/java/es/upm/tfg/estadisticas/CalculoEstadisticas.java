package es.upm.tfg.estadisticas;

import es.upm.tfg.estadisticas.Apunte.Lado;
import es.upm.tfg.estadisticas.EstadisticasDto.PuntoSaldo;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cuentas de las estadísticas de un hijo, sin base de datos (se prueba sola). Lo que se mueve
 * entre sus propias cuentas (meter o sacar de una hucha) cambia la serie de saldo pero no es ni
 * ingreso ni gasto.
 *
 * <ul>
 *   <li><b>Ingresos por tipo:</b> lo que llega de fuera (tareas, paga, interés...).</li>
 *   <li><b>Gastos por categoría:</b> lo que sale; una devolución de compra resta del gasto de su
 *   categoría en vez de contar como ingreso.</li>
 *   <li>Una <b>corrección</b> resta del ingreso o gasto que anula, no cuenta como uno nuevo.</li>
 *   <li><b>Tasa de ahorro</b> = (ingresos − gastos) / ingresos, entre 0 y 1: la parte de lo que
 *   ha ganado que no ha gastado, la definición habitual de tasa de ahorro personal.</li>
 * </ul>
 */
final class CalculoEstadisticas {

    static final String DEVOLUCION_COMPRA = "DEVOLUCION_COMPRA";
    static final String CORRECCION = "CORRECCION";
    static final String INTERES = "INTERES";

    /**
     * Resultado sin las categorías resueltas: {@code gastos} va por id de categoría (o {@code null}) y
     * {@code sinCategoria} reparte lo de la clave {@code null} por tipo de movimiento (su origen:
     * una transferencia, una donación, un impuesto...).
     */
    record Resultado(List<PuntoSaldo> serie, Map<String, Long> ingresos, Map<Long, Long> gastos,
            Map<String, Long> sinCategoria, long interes, double tasaAhorro) {
    }

    private CalculoEstadisticas() {
    }

    /**
     * @param periodos inicio de cada periodo, en orden
     * @param finales instante en que termina cada periodo (el último, al final de {@code hasta})
     * @param monedero saldo del monedero al empezar el primer periodo
     * @param huchas saldo de las huchas al empezar el primer periodo
     * @param apuntes movimientos del intervalo, en orden
     */
    static Resultado calcular(List<LocalDate> periodos, List<Instant> finales, long monedero, long huchas,
            List<Apunte> apuntes) {
        Map<String, Long> ingresos = new TreeMap<>();
        Map<Long, Long> gastos = new HashMap<>();
        Map<String, Long> sinCategoria = new TreeMap<>();
        List<PuntoSaldo> serie = new ArrayList<>();
        int periodo = 0;
        for (Apunte a : apuntes) {
            while (periodo < periodos.size() && !a.creadoEn().isBefore(finales.get(periodo))) {
                serie.add(new PuntoSaldo(periodos.get(periodo++), monedero, huchas));
            }
            monedero += delta(a, Lado.MONEDERO);
            huchas += delta(a, Lado.HUCHA);
            contar(a, ingresos, gastos, sinCategoria);
        }
        while (periodo < periodos.size()) {
            serie.add(new PuntoSaldo(periodos.get(periodo++), monedero, huchas));
        }
        ingresos.values().removeIf(v -> v <= 0);
        gastos.values().removeIf(v -> v <= 0);
        sinCategoria.values().removeIf(v -> v <= 0);
        long totalIngresos = ingresos.values().stream().mapToLong(Long::longValue).sum();
        long totalGastos = gastos.values().stream().mapToLong(Long::longValue).sum();
        double tasa = totalIngresos == 0 ? 0
                : Math.max(0, Math.min(1, (double) (totalIngresos - totalGastos) / totalIngresos));
        return new Resultado(serie, new LinkedHashMap<>(ingresos), gastos, sinCategoria, ingresos.getOrDefault(INTERES, 0L),
                Math.round(tasa * 10_000) / 10_000.0);
    }

    private static long delta(Apunte a, Lado lado) {
        long d = 0;
        if (a.destino() == lado) {
            d += a.cantidad();
        }
        if (a.origen() == lado) {
            d -= a.cantidad();
        }
        return d;
    }

    private static void contar(Apunte a, Map<String, Long> ingresos, Map<Long, Long> gastos,
            Map<String, Long> sinCategoria) {
        if (!a.entra() && !a.sale()) {
            return; // entre sus propias cuentas
        }
        boolean correccion = CORRECCION.equals(a.tipo());
        String tipo = correccion ? a.tipoCorregido() : a.tipo();
        Long categoria = correccion ? a.categoriaCorregida() : a.categoriaId();
        // Una corrección va en sentido contrario al original: se cuenta el original en negativo.
        boolean entra = correccion ? a.sale() : a.entra();
        long cantidad = correccion ? -a.cantidad() : a.cantidad();
        if (entra && !DEVOLUCION_COMPRA.equals(tipo)) {
            ingresos.merge(tipo, cantidad, Long::sum);
            return;
        }
        long gasto = entra ? -cantidad : cantidad; // una devolución resta de lo gastado
        gastos.merge(categoria, gasto, Long::sum);
        if (categoria == null) {
            sinCategoria.merge(DEVOLUCION_COMPRA.equals(tipo) ? "COMPRA" : tipo, gasto, Long::sum);
        }
    }
}
