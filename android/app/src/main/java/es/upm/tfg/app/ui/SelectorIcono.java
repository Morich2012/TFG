package es.upm.tfg.app.ui;

import android.content.Context;
import android.widget.GridLayout;
import android.widget.ImageView;

import es.upm.tfg.app.R;

/**
 * Rejilla con los 16 iconos de recompensa; el elegido lleva el anillo azul (como los avatares). Cada
 * icono se anuncia con su nombre y el lector de pantalla dice si está seleccionado.
 */
final class SelectorIcono {

    private final ImageView[] botones = new ImageView[Iconos.CODIGOS.length];
    private int elegido;

    SelectorIcono(GridLayout rejilla, String inicial) {
        Context c = rejilla.getContext();
        String[] nombres = c.getResources().getStringArray(R.array.iconos_recompensa);
        int lado = c.getResources().getDimensionPixelSize(R.dimen.avatar_elegible);
        int margen = c.getResources().getDimensionPixelSize(R.dimen.avatar_margen);
        for (int i = 0; i < botones.length; i++) {
            ImageView b = new ImageView(c);
            b.setImageResource(Iconos.dibujo(i));
            b.setBackgroundResource(R.drawable.fondo_avatar);
            b.setPadding(margen * 2, margen * 2, margen * 2, margen * 2);
            b.setContentDescription(nombres[i]);
            b.setFocusable(true);
            int posicion = i;
            b.setOnClickListener(v -> elegir(posicion));
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = lado;
            p.height = lado;
            p.setMargins(margen, margen, margen, margen);
            rejilla.addView(b, p);
            botones[i] = b;
        }
        elegir(Math.max(0, Iconos.posicion(inicial)));
    }

    void elegir(String codigo) {
        int i = Iconos.posicion(codigo);
        if (i >= 0) {
            elegir(i);
        }
    }

    private void elegir(int posicion) {
        elegido = posicion;
        for (int i = 0; i < botones.length; i++) {
            botones[i].setSelected(i == posicion);
        }
    }

    String codigo() {
        return Iconos.CODIGOS[elegido];
    }
}
