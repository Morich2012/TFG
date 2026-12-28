package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;

/**
 * Cambio de pestaña común a las barras del hijo y del adulto. Cada pestaña es una actividad; se
 * abren y se cierran sin animación (también en Android 14 o más, que pide decirlo de otra forma:
 * si no, la pantalla que se cierra se funde con la nueva y la barra parece temblar) y sin apilarse: debajo solo queda el Inicio, así que «atrás» desde cualquier
 * pestaña vuelve al Inicio y desde el Inicio sale de la app. Las barras no marcan la pestaña nueva
 * en la pantalla de origen (el escuchador devuelve false): si no, al volver con «atrás» el Inicio
 * seguiría con otra pestaña marcada y pulsarla no haría nada.
 */
final class Pestanas {

    private Pestanas() {
    }

    static void ir(Activity desde, Class<?> destino, Class<?> inicio) {
        Intent i = new Intent(desde, destino).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        i.addFlags(destino == inicio ? Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
                : Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            desde.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0);
            desde.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0);
        }
        desde.startActivity(i);
        sinAnimacion(desde);
        if (desde.getClass() != inicio) {
            desde.finish(); // solo el Inicio queda debajo
            sinAnimacion(desde);
        }
    }

    @SuppressWarnings("deprecation") // la forma de Android 13 o menos
    private static void sinAnimacion(Activity a) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            a.overridePendingTransition(0, 0);
        }
    }
}
