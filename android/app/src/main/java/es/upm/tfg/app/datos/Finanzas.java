package es.upm.tfg.app.datos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Cálculos que la app enseña al hijo para que vea las consecuencias de ahorrar o gastar. Son solo
 * explicaciones: los saldos y el interés de verdad los calcula el servidor, con las mismas reglas
 * (interés = floor(base × tipo_pb / 10000) por periodo; en simple la base no incluye los intereses).
 *
 * <p>No depende de Android, para probarlo en la JVM.</p>
 */
public final class Finanzas {

    /** Tope de periodos que se simulan (10 años semanales): más allá no tiene sentido para un niño. */
    static final int MAXIMO_PERIODOS = 520;

    private Finanzas() {
    }

    /**
     * Precio tras {@code meses} subidas de inflación, como en el servidor: el precio exacto sube con
     * 4 decimales cada mes y se cobra su redondeo (mínimo 1).
     */
    public static long precioTrasInflacion(long precio, int tipoMensualPb, int meses) {
        BigDecimal exacto = BigDecimal.valueOf(precio);
        BigDecimal factor = BigDecimal.valueOf(10_000L + tipoMensualPb);
        for (int i = 0; i < meses; i++) {
            exacto = exacto.multiply(factor).divide(BigDecimal.valueOf(10_000), 4, RoundingMode.HALF_UP);
        }
        return Math.max(1, exacto.setScale(0, RoundingMode.HALF_UP).longValue());
    }

    /** Parte de la paga que va a la hucha: floor(cantidad × porcentaje / 100), como en el servidor. */
    public static long ahorroDePaga(long cantidad, int porcentaje) {
        return cantidad * porcentaje / 100;
    }

    /** Interés de un periodo con la regla del servidor. */
    public static long interes(long base, int tipoPb) {
        return base * tipoPb / 10_000;
    }

    /**
     * Lo mínimo que tiene que haber para que el interés de un periodo llegue a 1 moneda (el servidor
     * redondea hacia abajo): con un 2 % hacen falta 50. 0 si no hay interés.
     */
    public static long minimoParaInteres(int tipoPb) {
        return tipoPb <= 0 ? 0 : (10_000 + tipoPb - 1) / tipoPb;
    }

    /**
     * Saldo de la hucha tras {@code periodos} sin tocarla. En simple, cada periodo suma el interés
     * de lo aportado (saldo menos intereses ya cobrados); en compuesto, el del saldo entero.
     */
    public static long saldoTras(long saldo, long interesesCobrados, int tipoPb, boolean compuesto, int periodos) {
        long aportado = Math.max(0, saldo - interesesCobrados);
        long s = saldo;
        for (int i = 0; i < periodos; i++) {
            s += interes(compuesto ? s : aportado, tipoPb);
        }
        return s;
    }

    /**
     * Cuántos periodos tardaría la hucha en llegar a la meta solo con el interés, o -1 si no llega
     * (sin saldo, interés 0 o más de {@link #MAXIMO_PERIODOS}).
     */
    public static int periodosHastaMeta(long saldo, long interesesCobrados, long meta, int tipoPb, boolean compuesto) {
        long aportado = Math.max(0, saldo - interesesCobrados);
        long s = saldo;
        for (int i = 0; i <= MAXIMO_PERIODOS; i++) {
            if (s >= meta) {
                return i;
            }
            long suma = interes(compuesto ? s : aportado, tipoPb);
            if (suma == 0) {
                return -1;
            }
            s += suma;
        }
        return -1;
    }

    /** Porcentaje entero (0-100) de la meta que ya tiene la hucha. */
    /** Máximo de semanas de bloqueo, como en el servidor. */
    public static final int SEMANAS_BLOQUEO_MAXIMO = 26;

    /**
     * Premio por bloquear una hucha (RF-20), con la misma fórmula que el servidor:
     * {@code floor(saldo × pb semanal × semanas / 10000)}, con el tope del 100 %.
     */
    public static long premioBloqueo(long saldo, int pbSemanal, int semanas) {
        long pb = Math.min(10_000L, (long) pbSemanal * Math.max(0, semanas));
        return Math.max(0, saldo) * pb / 10_000;
    }

    public static int porcentaje(long saldo, long meta) {
        if (meta <= 0) {
            return 0;
        }
        return (int) Math.min(100, saldo * 100 / meta);
    }

    /** Espacio que no se parte antes de «%»: «10 %» no queda en dos líneas. */
    public static final String PORCENTAJE = "\u00A0%";

    /** "2 %" o "1,5 %" a partir de puntos básicos. */
    public static String tipo(int tipoPb) {
        if (tipoPb % 100 == 0) {
            return (tipoPb / 100) + PORCENTAJE;
        }
        return String.format(Locale.forLanguageTag("es-ES"), "%.2f", tipoPb / 100.0)
                .replaceAll("0+$", "").replaceAll(",$", "") + PORCENTAJE;
    }

    /** Puntos básicos a partir de un porcentaje escrito por el adulto ("2", "1,5"), o -1 si no vale. */
    public static int puntosBasicos(String porcentaje) {
        try {
            double p = Double.parseDouble(porcentaje.trim().replace(',', '.'));
            long pb = Math.round(p * 100);
            return pb >= 1 && pb <= 10_000 && Math.abs(p * 100 - pb) < 1e-6 ? (int) pb : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** "5,00 €" a partir de céntimos. */
    public static String euros(long centimos) {
        return String.format(Locale.forLanguageTag("es-ES"), "%d,%02d €", centimos / 100, centimos % 100);
    }

    /** «2,50» (sin el símbolo): lo que valen unas bellotas en euros, redondeado al céntimo. */
    public static String eurosAproximados(long monedas, int monedasPorEuro) {
        long centimos = Math.round(monedas * 100.0 / monedasPorEuro);
        return String.format(Locale.forLanguageTag("es-ES"), "%d,%02d", centimos / 100, centimos % 100);
    }

    /** Bellotas que valen unos euros escritos por el adulto («2,5» o «2.50»), o -1 si no es un número. */
    public static long monedasDeEuros(String euros, int monedasPorEuro) {
        try {
            double e = Double.parseDouble(euros.trim().replace(',', '.'));
            return e < 0 || Double.isNaN(e) || Double.isInfinite(e) ? -1 : Math.round(e * monedasPorEuro);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** Euros (en céntimos) que valen unas monedas, o -1 si no salen céntimos exactos. */
    public static long centimos(long monedas, int monedasPorEuro) {
        if (monedasPorEuro <= 0 || monedas * 100 % monedasPorEuro != 0) {
            return -1;
        }
        return monedas * 100 / monedasPorEuro;
    }
}
