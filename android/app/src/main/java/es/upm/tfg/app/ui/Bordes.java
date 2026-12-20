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
 * que se estira por detrás de la barra de estado, que así queda también azul y con iconos blancos. Del
 * mismo modo, la barra inferior del hijo se estira por detrás de la barra de navegación del sistema.
 */
final class Bordes {

    private Bordes() {
    }

    static void respetarBarras(View raiz) {
        View barra = raiz.findViewById(R.id.barra);
        View inferior = raiz.findViewById(R.id.barra_inferior);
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
        int abajoInferior = inferior == null ? 0 : inferior.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, bordes) -> {
            Insets b = bordes.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            int arribaRaiz = barra == null ? arriba + b.top : arriba;
            // Con el teclado abierto, el hueco lo pone la raíz; sin él, la barra inferior.
            boolean teclado = bordes.isVisible(WindowInsetsCompat.Type.ime());
            int abajoRaiz = inferior == null || teclado ? abajo + b.bottom : abajo;
            v.setPadding(izquierda + b.left, arribaRaiz, derecha + b.right, abajoRaiz);
            if (barra != null) {
                barra.setPadding(barra.getPaddingLeft(), arribaBarra + b.top, barra.getPaddingRight(),
                        barra.getPaddingBottom());
            }
            if (inferior != null) {
                inferior.setPadding(inferior.getPaddingLeft(), inferior.getPaddingTop(),
                        inferior.getPaddingRight(), abajoInferior + (teclado ? 0 : b.bottom));
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
