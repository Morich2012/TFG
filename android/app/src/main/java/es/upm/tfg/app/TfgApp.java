package es.upm.tfg.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;

import es.upm.tfg.app.datos.AlmacenSesion;
import es.upm.tfg.app.datos.AvisosWorker;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.ui.Ayuda;
import es.upm.tfg.app.ui.GlosarioActivity;
import es.upm.tfg.app.ui.Sonidos;

/** Crea una sola vez el cliente de la API y el almacén de la sesión para toda la app. */
public class TfgApp extends Application {

    private AlmacenSesion almacen;
    private ClienteApi cliente;

    @Override
    public void onCreate() {
        super.onCreate();
        almacen = new AlmacenSesion(this);
        cliente = new ClienteApi(BuildConfig.API_URL, almacen);
        AvisosWorker.programar(this);
        Sonidos.cargar(this);
        // Las palabras de dinero de los textos fijos de cada pantalla, con su «?» (ui/Ayuda).
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(@NonNull Activity a) {
                if (!(a instanceof GlosarioActivity)) {
                    View raiz = a.getWindow().getDecorView();
                    raiz.post(() -> Ayuda.marcarPantalla(raiz));
                }
            }

            @Override
            public void onActivityCreated(@NonNull Activity a, Bundle b) {
            }

            @Override
            public void onActivityStarted(@NonNull Activity a) {
            }

            @Override
            public void onActivityPaused(@NonNull Activity a) {
            }

            @Override
            public void onActivityStopped(@NonNull Activity a) {
            }

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b) {
            }

            @Override
            public void onActivityDestroyed(@NonNull Activity a) {
            }
        });
    }

    public AlmacenSesion almacen() {
        return almacen;
    }

    public ClienteApi cliente() {
        return cliente;
    }
}
