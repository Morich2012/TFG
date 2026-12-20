package es.upm.tfg.app.datos;

import java.util.List;

/**
 * Ritmo de ahorro de una hucha, para decirle al hijo cuándo la llenará y simular otros ritmos.
 * Si su paga manda una parte a esa hucha, el ritmo es esa parte (fijo y seguro); si no, lo que ha
 * metido de verdad en las últimas 4 semanas, descontando lo que ha sacado. El interés no cuenta:
 * la estimación es prudente y premia su esfuerzo, no el de la regla.
 */
public final class Ritmos {

    /** Días de historial que se miran para el ritmo real. */
    public static final int DIAS = 28;
    /** Más allá de esto no se da fecha: desanima más que ayuda. */
    public static final int SEMANAS_MAXIMAS = 52;

    private Ritmos() {
    }

    /** Si la paga activa manda una parte a esta hucha. */
    public static boolean dePaga(Dto.ReglaPaga paga, long huchaId) {
        return paga != null && !Boolean.FALSE.equals(paga.activa) && paga.huchaDestinoId != null
                && paga.huchaDestinoId == huchaId && paga.porcentajeAhorro != null && paga.porcentajeAhorro > 0;
    }

    /** Monedas por semana que entran en la hucha (0 si no entra nada o sale más de lo que entra). */
    public static double semanal(Dto.ReglaPaga paga, long huchaId, List<Dto.Movimiento> ultimos) {
        if (dePaga(paga, huchaId)) {
            long porPaga = Finanzas.ahorroDePaga(paga.cantidad, paga.porcentajeAhorro);
            return "MENSUAL".equals(paga.periodicidad) ? porPaga * 12 / 52.0 : porPaga;
        }
        long neto = 0;
        if (ultimos != null) {
            for (Dto.Movimiento m : ultimos) {
                if ("INTERES".equals(m.tipo) || "BONIFICACION_BLOQUEO".equals(m.tipo)) {
                    continue;
                }
                neto += "SALIDA".equals(m.sentido) ? -m.cantidad : m.cantidad;
            }
        }
        return Math.max(0, neto) / (DIAS / 7.0);
    }

    /** Semanas hasta reunir {@code faltan} a {@code porSemana}; 0 si ya está; -1 si nunca llega. */
    public static int semanasHasta(long faltan, double porSemana) {
        if (faltan <= 0) {
            return 0;
        }
        if (porSemana <= 0) {
            return -1;
        }
        return (int) Math.ceil(faltan / porSemana);
    }
}
