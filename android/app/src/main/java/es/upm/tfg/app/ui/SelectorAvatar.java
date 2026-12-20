package es.upm.tfg.app.ui;

import android.content.Context;
import android.widget.GridLayout;
import android.widget.ImageView;

import es.upm.tfg.app.R;

/**
 * Rellena una rejilla con los 8 animales y recuerda cuál está elegido (con un anillo azul). Cada
 * animal se anuncia con su nombre; el lector de pantalla dice además si está seleccionado.
 */
final class SelectorAvatar {

    private final ImageView[] botones = new ImageView[Avatares.CUANTOS];
    private int elegido;

    SelectorAvatar(GridLayout rejilla, String inicial) {
        Context c = rejilla.getContext();
        String[] nombres = c.getResources().getStringArray(R.array.avatares);
        int lado = c.getResources().getDimensionPixelSize(R.dimen.avatar_elegible);
        int margen = c.getResources().getDimensionPixelSize(R.dimen.avatar_margen);
        for (int i = 0; i < botones.length; i++) {
            ImageView b = new ImageView(c);
            b.setImageResource(Avatares.dibujo(Avatares.codigo(i + 1)));
            b.setBackgroundResource(R.drawable.fondo_avatar);
            b.setPadding(margen, margen, margen, margen);
            b.setContentDescription(nombres[i]);
            b.setFocusable(true);
            int numero = i + 1;
            b.setOnClickListener(v -> elegir(numero));
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = lado;
            p.height = lado;
            p.setMargins(margen, margen, margen, margen);
            rejilla.addView(b, p);
            botones[i] = b;
        }
        elegir(Avatares.numero(inicial));
    }

    private void elegir(int numero) {
        elegido = numero;
        for (int i = 0; i < botones.length; i++) {
            botones[i].setSelected(i + 1 == numero);
        }
    }

    String codigo() {
        return Avatares.codigo(elegido);
    }
}
