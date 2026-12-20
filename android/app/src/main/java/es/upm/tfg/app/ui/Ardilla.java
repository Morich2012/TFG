package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/** La mascota de la app: una ardilla que crece con el hijo, con un dibujo por etapa educativa (1 a 5). */
final class Ardilla {

    private static final int[] DIBUJOS = {
            R.drawable.ardilla_1, R.drawable.ardilla_2, R.drawable.ardilla_3, R.drawable.ardilla_4,
            R.drawable.ardilla_5};

    private Ardilla() {
    }

    /** Dibujo de la etapa; fuera de 1-5 (o sin dato) se ajusta a la más cercana. */
    static int dibujo(Integer etapa) {
        int e = etapa == null ? 1 : Math.max(1, Math.min(DIBUJOS.length, etapa));
        return DIBUJOS[e - 1];
    }
}
