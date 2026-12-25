package es.upm.tfg.app.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/** Desde Android 13 hay que pedir permiso para enseñar notificaciones: se pide una vez al entrar. */
final class PermisoAvisos {

    private static final int PETICION = 41;

    private PermisoAvisos() {
    }

    static void pedirSiFalta(Activity a) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (ContextCompat.checkSelfPermission(a, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        var prefs = a.getSharedPreferences("avisos", Activity.MODE_PRIVATE);
        if (prefs.getBoolean("permiso_pedido", false)) {
            return;
        }
        prefs.edit().putBoolean("permiso_pedido", true).apply();
        ActivityCompat.requestPermissions(a, new String[] {Manifest.permission.POST_NOTIFICATIONS}, PETICION);
    }
}
