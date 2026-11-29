package es.upm.tfg.app.ui;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Desde Android 15 (targetSdk 35 o más) las apps se dibujan detrás de la barra de estado y de la de
 * navegación. Esto suma al relleno original de la vista raíz el espacio que ocupan esas barras y el
 * teclado, para que ningún campo quede tapado.
 */
final class Bordes {

    private Bordes() {
    }

    static void respetarBarras(View raiz) {
        int izquierda = raiz.getPaddingLeft();
        int arriba = raiz.getPaddingTop();
        int derecha = raiz.getPaddingRight();
        int abajo = raiz.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, bordes) -> {
            Insets b = bordes.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(izquierda + b.left, arriba + b.top, derecha + b.right, abajo + b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
