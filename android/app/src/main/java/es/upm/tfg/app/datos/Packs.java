package es.upm.tfg.app.datos;

import java.util.Locale;

/**
 * Precio por unidad (mecánica COMPARAR_PRECIOS): «2,4 cada uno». Comparar con fracciones exactas
 * (precio × unidades cruzadas) para que el redondeo al enseñarlo no engañe.
 */
public final class Packs {

    private Packs() {
    }

    /** «2,4», «3», «2,67»: hasta dos decimales, sin ceros de más. */
    public static String unitario(long precio, int unidades) {
        String s = String.format(Locale.forLanguageTag("es-ES"), "%.2f", (double) precio / unidades);
        return s.replaceAll(",?0+$", "");
    }

    /** Lo que se ahorra con el pack frente a comprar las mismas unidades sueltas (negativo si sale más caro). */
    public static long ahorro(long precioUnidad, int unidades, long precioPack) {
        return precioUnidad * unidades - precioPack;
    }

    /** "A" o "B": la de menor precio por unidad. */
    public static String masBarata(int ua, long pa, int ub, long pb) {
        return pa * ub < pb * ua ? "A" : "B";
    }
}
