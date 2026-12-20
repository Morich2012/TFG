package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/**
 * Los 8 avatares de animales. En el servidor el avatar es un texto libre; la app guarda
 * «avatar-1» … «avatar-8» y cualquier otro valor se pinta como el primero (el zorro).
 */
final class Avatares {

    static final String POR_DEFECTO = "avatar-1";

    private static final int[] DIBUJOS = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3,
            R.drawable.avatar_4, R.drawable.avatar_5, R.drawable.avatar_6, R.drawable.avatar_7, R.drawable.avatar_8};

    static final int CUANTOS = DIBUJOS.length;

    private Avatares() {
    }

    /** De 1 a {@link #CUANTOS}; 1 si el texto no es uno de los nuestros. */
    static int numero(String avatar) {
        if (avatar != null && avatar.startsWith("avatar-")) {
            try {
                int n = Integer.parseInt(avatar.substring("avatar-".length()));
                if (n >= 1 && n <= CUANTOS) {
                    return n;
                }
            } catch (NumberFormatException ignorado) {
                // cae al de por defecto
            }
        }
        return 1;
    }

    static String codigo(int numero) {
        return "avatar-" + numero;
    }

    static int dibujo(String avatar) {
        return DIBUJOS[numero(avatar) - 1];
    }
}
