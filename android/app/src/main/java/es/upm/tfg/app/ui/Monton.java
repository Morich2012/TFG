package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/**
 * El montón de bellotas del monedero del hijo: crece con las bellotas que tiene para gastar. Los
 * rangos son cortos al principio para que cada bellota se note (0, 1, 2… 5, 6-7, 8-9…) y algo más
 * largos después, hasta «80 o más». Los dibujos los genera {@code herramientas/montones.py}, con los
 * mismos umbrales.
 */
final class Monton {

    /** Primera bellota de cada dibujo (el mismo orden que {@code UMBRALES} en montones.py). */
    static final int[] UMBRALES = {0, 1, 2, 3, 4, 5, 6, 8, 10, 12, 15, 18, 21, 25, 30, 35, 40, 45, 50, 60, 70, 80};
    static final int ETAPAS = UMBRALES.length;

    private static final int[] DIBUJOS = {
            R.drawable.monton_01, R.drawable.monton_02, R.drawable.monton_03, R.drawable.monton_04,
            R.drawable.monton_05, R.drawable.monton_06, R.drawable.monton_07, R.drawable.monton_08,
            R.drawable.monton_09, R.drawable.monton_10, R.drawable.monton_11, R.drawable.monton_12,
            R.drawable.monton_13, R.drawable.monton_14, R.drawable.monton_15, R.drawable.monton_16,
            R.drawable.monton_17, R.drawable.monton_18, R.drawable.monton_19, R.drawable.monton_20,
            R.drawable.monton_21, R.drawable.monton_22};

    private Monton() {
    }

    /** Dibujo que toca, de 1 a {@link #ETAPAS}, para un saldo (un saldo negativo cuenta como 0). */
    static int etapa(long saldo) {
        int etapa = 1;
        while (etapa < ETAPAS && saldo >= UMBRALES[etapa]) {
            etapa++;
        }
        return etapa;
    }

    static int dibujo(int etapa) {
        return DIBUJOS[Math.min(ETAPAS, Math.max(1, etapa)) - 1];
    }
}
