package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/**
 * El árbol del monedero del hijo: crece con las bellotas que tiene para gastar, de 10 en 10
 * (0-9 es la etapa 1, 10-19 la 2… y 190 o más la 20). Los dibujos los genera
 * {@code herramientas/arboles.py}.
 */
final class Arbol {

    static final int ETAPAS = 20;
    static final int PASO = 10;

    private static final int[] DIBUJOS = {
            R.drawable.arbol_01, R.drawable.arbol_02, R.drawable.arbol_03, R.drawable.arbol_04, R.drawable.arbol_05,
            R.drawable.arbol_06, R.drawable.arbol_07, R.drawable.arbol_08, R.drawable.arbol_09, R.drawable.arbol_10,
            R.drawable.arbol_11, R.drawable.arbol_12, R.drawable.arbol_13, R.drawable.arbol_14, R.drawable.arbol_15,
            R.drawable.arbol_16, R.drawable.arbol_17, R.drawable.arbol_18, R.drawable.arbol_19, R.drawable.arbol_20};

    private Arbol() {
    }

    /** Etapa del árbol, de 1 a 20, para un saldo (un saldo negativo cuenta como 0). */
    static int etapa(long saldo) {
        return (int) Math.min(ETAPAS, Math.max(0, saldo) / PASO + 1);
    }

    /** Bellotas que faltan para la etapa siguiente, o 0 si ya está en la última. */
    static long falta(long saldo) {
        int etapa = etapa(saldo);
        return etapa == ETAPAS ? 0 : (long) etapa * PASO - Math.max(0, saldo);
    }

    static int dibujo(int etapa) {
        return DIBUJOS[Math.min(ETAPAS, Math.max(1, etapa)) - 1];
    }
}
