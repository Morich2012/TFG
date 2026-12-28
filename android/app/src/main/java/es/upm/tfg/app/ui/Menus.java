package es.upm.tfg.app.ui;

import android.app.Activity;
import android.view.MenuItem;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.ErrorApi;

/** Opciones del menú común a las pantallas principales. */
final class Menus {

    private Menus() {
    }

    static boolean manejar(Activity a, MenuItem item, Runnable actualizar) {
        int id = item.getItemId();
        if (id == R.id.actualizar) {
            actualizar.run();
            return true;
        }
        if (id == R.id.sonidos) {
            boolean ahora = !Sonidos.activados(a);
            Sonidos.activar(a, ahora);
            item.setChecked(ahora);
            Sonidos.tocar(a, Sonidos.POP); // si se acaban de poner, se oye uno de muestra
            return true;
        }
        if (id == R.id.aprende) {
            a.startActivity(new android.content.Intent(a, AprendeActivity.class));
            return true;
        }
        if (id == R.id.diccionario) {
            Ayuda.abrirDiccionario(a);
            return true;
        }
        if (id == R.id.privacidad) {
            Privacidad.mostrar(a);
            return true;
        }
        if (id == R.id.cerrar_sesion) {
            // Se confirma: un hijo que cierra sesión sin querer necesita que un adulto le dé otro código.
            boolean hijo = "HIJO".equals(Navegacion.app(a).almacen().sesion().rol);
            Dialogos.confirmar(a, a.getString(R.string.cerrar_sesion_pregunta),
                    a.getString(hijo ? R.string.cerrar_sesion_hijo : R.string.cerrar_sesion_adulto),
                    a.getString(R.string.cerrar_sesion), () -> cerrarSesion(a));
            return true;
        }
        return false;
    }

    /** Revoca el dispositivo en el servidor (DELETE /sesiones/actual) y borra la sesión local. */
    private static void cerrarSesion(Activity a) {
        ClienteApi cliente = Navegacion.app(a).cliente();
        cliente.enviar(cliente.api().cerrarSesion(), new ClienteApi.Resultado<Void>() {
            @Override
            public void ok(Void nada) {
                Navegacion.volverAlInicio(a, false);
            }

            @Override
            public void error(ErrorApi e) {
                // Sin conexión la sesión local se borra igualmente; un adulto puede revocar el dispositivo.
                Navegacion.volverAlInicio(a, false);
            }
        });
    }
}
