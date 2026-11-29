package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;

/** Saltos entre pantallas que se repiten en varias actividades. */
final class Navegacion {

    private Navegacion() {
    }

    static TfgApp app(Activity a) {
        return (TfgApp) a.getApplication();
    }

    /** Abre la pantalla principal del rol de la sesión y cierra las anteriores. */
    static void abrirPrincipal(Activity desde, SesionGuardada sesion) {
        Class<?> destino = sesion.esAdulto() ? AdultoActivity.class : HijoActivity.class;
        desde.startActivity(new Intent(desde, destino).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        desde.finish();
    }

    /** Borra la sesión y vuelve a la bienvenida (al cerrar sesión o si el servidor la revoca). */
    static void volverAlInicio(Activity desde, boolean caducada) {
        app(desde).cliente().olvidarSesion();
        if (caducada) {
            Toast.makeText(desde, R.string.sesion_caducada, Toast.LENGTH_LONG).show();
        }
        desde.startActivity(new Intent(desde, InicioActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        desde.finish();
    }
}
