package es.upm.tfg.app.ui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import android.content.Context;

import es.upm.tfg.app.R;

/** Textos con formato que se usan en varias pantallas. */
final class Textos {

    private Textos() {
    }

    /** "1 moneda", "40 monedas". Los saldos son enteros (céntimos o monedas), nunca decimales. */
    static String monedas(Context c, long cantidad) {
        int plural = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, cantidad));
        return c.getResources().getQuantityString(R.plurals.monedas, plural, cantidad);
    }

    /** Hora local (HH:mm) de un instante ISO-8601 del servidor, p. ej. la caducidad de un código. */
    static String hora(String instante) {
        try {
            return DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(instante));
        } catch (RuntimeException e) {
            return "—";
        }
    }
}
