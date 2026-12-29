package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.OvershootInterpolator;

import com.google.android.material.bottomnavigation.BottomNavigationView;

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

    /**
     * Cada pantalla trae su propia barra, y Material (1.12) coloca el icono y la píldora de la
     * pestaña en un segundo paso: el primer fotograma de la barra nueva sale con todos los iconos
     * unos píxeles más arriba y sin píldora, y en el siguiente bajan a su sitio (el «saltito» de
     * todos a la vez al cambiar de pestaña). Por eso, antes del primer dibujo, se le pide que lo
     * coloque ya (volver a poner el ancho de la píldora lo hace en el acto) y se repite la colocación
     * sin dibujar ese fotograma; mientras, sigue viéndose la pantalla anterior, con la barra igual.
     * Ya bien colocada, la píldora de la pestaña nueva crece desde el centro y su icono da un botecito.
     */
    static void preparar(BottomNavigationView barra, int actual) {
        barra.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            private boolean primero = true;

            @Override
            public boolean onPreDraw() {
                if (primero) {
                    primero = false;
                    barra.setItemActiveIndicatorWidth(barra.getItemActiveIndicatorWidth());
                    return false; // se vuelve a colocar, ahora bien, antes de dibujar nada
                }
                barra.getViewTreeObserver().removeOnPreDrawListener(this);
                animarElegida(barra, actual);
                return true;
            }
        });
    }

    private static void animarElegida(BottomNavigationView barra, int actual) {
        View opcion = barra.findViewById(actual);
        if (opcion == null || !Animar.activas()) {
            return;
        }
        View pildora = opcion.findViewById(com.google.android.material.R.id.navigation_bar_item_active_indicator_view);
        if (pildora != null) {
            pildora.setScaleX(0.4f);
            pildora.setAlpha(0.3f);
            pildora.animate().scaleX(1f).alpha(1f).setDuration(260)
                    .setInterpolator(new OvershootInterpolator(1.6f)).start();
        }
        View icono = opcion.findViewById(com.google.android.material.R.id.navigation_bar_item_icon_view);
        if (icono != null) {
            Animar.botar(icono);
        }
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
