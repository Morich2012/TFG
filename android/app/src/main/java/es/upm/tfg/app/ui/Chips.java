package es.upm.tfg.app.ui;

import android.text.TextUtils;
import android.view.View;

import androidx.annotation.DrawableRes;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipDrawable;
import com.google.android.material.chip.ChipGroup;

import es.upm.tfg.app.R;

/**
 * Opciones en forma de chip para elegir una cosa entre pocas (un hijo, un tipo, una categoría), en
 * lugar de un desplegable: se ven todas a la vez y se elige con un toque. Usan el estilo «filtro» de
 * Material 3, que colorea el fondo del elegido; así se nota aunque el chip lleve icono y no el tic.
 */
final class Chips {

    private Chips() {
    }

    /** Añade una opción con texto; {@code valor} es lo que devuelve {@link #elegido}. */
    static Chip opcion(ChipGroup grupo, CharSequence texto, long valor) {
        Chip c = new Chip(grupo.getContext());
        c.setChipDrawable(ChipDrawable.createFromAttributes(grupo.getContext(), null, 0,
                com.google.android.material.R.style.Widget_Material3_Chip_Filter));
        c.setId(View.generateViewId());
        c.setTag(valor);
        c.setTextAppearanceResource(R.style.Texto_Chip);
        c.setEllipsize(TextUtils.TruncateAt.END); // con letra muy grande, «…» en vez de cortar la palabra
        c.setContentDescription(texto);
        c.setText(texto);
        c.setCheckable(true);
        grupo.addView(c);
        return c;
    }

    /** Opción con un dibujo delante (avatar o icono); el elegido se ve por el color del fondo. */
    static Chip opcion(ChipGroup grupo, CharSequence texto, long valor, @DrawableRes int dibujo) {
        Chip c = opcion(grupo, texto, valor);
        c.setChipIconResource(dibujo);
        c.setChipIconVisible(true);
        c.setChipIconSizeResource(R.dimen.icono_chip);
        c.setCheckedIconVisible(false);
        return c;
    }

    static void marcar(ChipGroup grupo, long valor) {
        for (int i = 0; i < grupo.getChildCount(); i++) {
            View v = grupo.getChildAt(i);
            if (Long.valueOf(valor).equals(v.getTag())) {
                grupo.check(v.getId());
                return;
            }
        }
    }

    /** El valor de la opción elegida, o {@code null} si no hay ninguna. */
    static Long elegido(ChipGroup grupo) {
        View v = grupo.findViewById(grupo.getCheckedChipId());
        return v == null ? null : (Long) v.getTag();
    }
}
