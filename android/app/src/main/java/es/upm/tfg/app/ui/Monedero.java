package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import androidx.annotation.Nullable;
import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.MonederoBinding;
import es.upm.tfg.app.datos.Finanzas;

/**
 * El monedero del hijo, igual en Tienda y Huchas (la tarjeta {@code monedero.xml}): el montón de
 * bellotas (que crece con lo que tiene), cuántas tiene y cuánto valen en euros. En el Inicio solo va
 * el número con el logo de la bellota.
 */
final class Monedero {

    private Monedero() {
    }

    /**
     * Pinta la tarjeta. Con {@code claveMiembro} (cuando el saldo ya ha llegado del servidor), si el
     * montón ha pasado a un dibujo más grande desde la última vez que lo vio, da un saltito; si gasta,
     * cambia sin más.
     */
    static void pintar(MonederoBinding v, long saldo, int monedasPorEuro, @Nullable String claveMiembro) {
        Context c = v.getRoot().getContext();
        int etapa = Monton.etapa(saldo);
        v.monton.setImageResource(Monton.dibujo(etapa));
        v.monton.setOnClickListener(x -> SaltanBellotas.desde(x));
        v.saldo.setText(Textos.monedas(c, saldo));
        String euros = euros(c, saldo, monedasPorEuro);
        v.saldoEuros.setText(euros);
        v.saldoEuros.setVisibility(euros == null ? View.GONE : View.VISIBLE);
        v.getRoot().setContentDescription(descripcion(c, saldo, euros));
        if (claveMiembro != null && crecio(c, claveMiembro, etapa)) {
            v.getRoot().announceForAccessibility(c.getString(R.string.monton_crecio));
            Sonidos.bellotas(c, 4);
            if (ValueAnimator.areAnimatorsEnabled()) {
                v.monton.setScaleX(0.5f);
                v.monton.setScaleY(0.5f);
                v.monton.animate().scaleX(1f).scaleY(1f).setDuration(700)
                        .setInterpolator(new OvershootInterpolator(2.5f)).start();
            }
        }
    }

    /** Apunta el dibujo que ha visto y dice si es más grande que el de la última vez. */
    private static boolean crecio(Context c, String claveMiembro, int etapa) {
        SharedPreferences p = c.getSharedPreferences(Celebracion.PREFERENCIAS, Context.MODE_PRIVATE);
        String clave = "monton-" + claveMiembro;
        int antes = p.getInt(clave, 0);
        if (antes != etapa) {
            p.edit().putInt(clave, etapa).apply();
        }
        return antes > 0 && etapa > antes;
    }

    /** «Equivale a 4,10 €», o null si la familia no tiene tipo de cambio o no salen céntimos exactos. */
    @Nullable
    static String euros(Context c, long saldo, int monedasPorEuro) {
        if (monedasPorEuro <= 0) {
            return null;
        }
        long centimos = Finanzas.centimos(saldo, monedasPorEuro);
        return centimos >= 0 ? c.getString(R.string.equivale_a, Finanzas.euros(centimos)) : null;
    }

    static String descripcion(Context c, long saldo, @Nullable String euros) {
        String s = c.getString(R.string.saldo_descripcion, Textos.monedas(c, saldo));
        return euros == null ? s : s + ". " + euros;
    }
}
