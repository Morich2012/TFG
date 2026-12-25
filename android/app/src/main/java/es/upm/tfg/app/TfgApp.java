package es.upm.tfg.app;

import android.app.Application;

import es.upm.tfg.app.datos.AlmacenSesion;
import es.upm.tfg.app.datos.AvisosWorker;
import es.upm.tfg.app.datos.ClienteApi;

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
    }

    public AlmacenSesion almacen() {
        return almacen;
    }

    public ClienteApi cliente() {
        return cliente;
    }
}
