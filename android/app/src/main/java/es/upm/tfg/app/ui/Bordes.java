package es.upm.tfg.app.ui;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.view.WindowInsetsCompat;

import es.upm.tfg.app.R;

/**
 * Desde Android 15 (targetSdk 35 o más) las apps se dibujan detrás de la barra de estado y de la de
 * navegación. Esto suma al relleno original de la vista raíz el espacio que ocupan esas barras y el
 * teclado, para que ningún campo quede tapado. Si la pantalla tiene la barra superior azul, es ella la
 * que se estira por detrás de la barra de estado, que así queda también azul y con iconos blancos.
 */
final class Bordes {

    private Bordes() {
    }

    static void respetarBarras(View raiz) {
        View barra = raiz.findViewById(R.id.barra);
        if (raiz.getContext() instanceof Activity actividad) {
            WindowInsetsControllerCompat control =
                    WindowCompat.getInsetsController(actividad.getWindow(), raiz);
            control.setAppearanceLightStatusBars(barra == null);
            control.setAppearanceLightNavigationBars(true);
        }
        int izquierda = raiz.getPaddingLeft();
        int arriba = raiz.getPaddingTop();
        int derecha = raiz.getPaddingRight();
        int abajo = raiz.getPaddingBottom();
        int arribaBarra = barra == null ? 0 : barra.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, bordes) -> {
            Insets b = bordes.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            if (barra == null) {
                v.setPadding(izquierda + b.left, arriba + b.top, derecha + b.right, abajo + b.bottom);
            } else {
                v.setPadding(izquierda + b.left, arriba, derecha + b.right, abajo + b.bottom);
                barra.setPadding(barra.getPaddingLeft(), arribaBarra + b.top, barra.getPaddingRight(),
                        barra.getPaddingBottom());
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
