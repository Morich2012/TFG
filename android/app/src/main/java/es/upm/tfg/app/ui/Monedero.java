package es.upm.tfg.app.ui;

import android.content.Context;
import android.view.View;
import androidx.annotation.Nullable;
import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.MonederoBinding;
import es.upm.tfg.app.datos.Finanzas;

/**
 * El monedero del hijo, igual en todas las pestañas: el árbol (que crece con las bellotas), cuántas
 * tiene y cuánto valen en euros. En Tienda y Huchas es la tarjeta {@code monedero.xml}; en el Inicio,
 * la versión pequeña de la cabecera.
 */
final class Monedero {

    private Monedero() {
    }

    static void pintar(MonederoBinding v, long saldo, int monedasPorEuro) {
        Context c = v.getRoot().getContext();
        v.arbol.setImageResource(Arbol.dibujo(Arbol.etapa(saldo)));
        v.saldo.setText(Textos.monedas(c, saldo));
        String euros = euros(c, saldo, monedasPorEuro);
        v.saldoEuros.setText(euros);
        v.saldoEuros.setVisibility(euros == null ? View.GONE : View.VISIBLE);
        v.getRoot().setContentDescription(descripcion(c, saldo, euros));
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
