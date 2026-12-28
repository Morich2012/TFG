package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Intent;

/**
 * Cambio de pestaña común a las barras del hijo y del adulto. Cada pestaña es una actividad; se
 * abren sin animación y sin apilarse: debajo solo queda el Inicio, así que «atrás» desde cualquier
 * pestaña vuelve al Inicio y desde el Inicio sale de la app. Las barras no marcan la pestaña nueva
 * en la pantalla de origen (el escuchador devuelve false): si no, al volver con «atrás» el Inicio
 * seguiría con otra pestaña marcada y pulsarla no haría nada.
 */
final class Pestanas {

    private Pestanas() {
    }

    /**
     * El icono de la pestaña recién abierta da un botecito, para que se note el cambio aunque las
     * pantallas se abran sin animación. La vista de cada opción de la barra tiene el id de su opción.
     */
    static void botarIcono(com.google.android.material.bottomnavigation.BottomNavigationView barra, int actual) {
        barra.post(() -> {
            android.view.View opcion = barra.findViewById(actual);
            android.view.View icono = opcion == null ? null
                    : opcion.findViewById(com.google.android.material.R.id.navigation_bar_item_icon_view);
            if (icono != null) {
                Animar.botar(icono);
            }
        });
    }

    static void ir(Activity desde, Class<?> destino, Class<?> inicio) {
        Intent i = new Intent(desde, destino).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        i.addFlags(destino == inicio ? Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
                : Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        desde.startActivity(i);
        desde.overridePendingTransition(0, 0);
        if (desde.getClass() != inicio) {
            desde.finish(); // solo el Inicio queda debajo
        }
    }
}
