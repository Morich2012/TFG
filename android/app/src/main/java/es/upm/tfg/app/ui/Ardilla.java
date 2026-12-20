package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/** La mascota de la app: una ardilla que crece con el hijo, con un dibujo por etapa educativa (1 a 5). */
final class Ardilla {

    private static final int[] DIBUJOS = {
            R.drawable.ardilla_1, R.drawable.ardilla_2, R.drawable.ardilla_3, R.drawable.ardilla_4,
            R.drawable.ardilla_5};

    /** Última etapa conocida del hijo de este móvil, para las pantallas que no la cargan. */
    private static Integer ultima;

    private Ardilla() {
    }

    static void recordar(Integer etapa) {
        ultima = etapa;
    }

    /** Dibujo de la última etapa conocida. */
    static int dibujo() {
        return dibujo(ultima);
    }

    /** Dibujo de la etapa; fuera de 1-5 (o sin dato) se ajusta a la más cercana. */
    static int dibujo(Integer etapa) {
        int e = etapa == null ? 1 : Math.max(1, Math.min(DIBUJOS.length, etapa));
        return DIBUJOS[e - 1];
    }
}
