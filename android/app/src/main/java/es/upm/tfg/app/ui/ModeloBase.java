package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.ErrorApi;
import retrofit2.Call;

/**
 * Lo común a los ViewModels de la tienda y las huchas: el cliente de la API, la sesión y la forma
 * de lanzar una acción (comprar, aportar...). Tras cada acción se recarga todo del servidor, que es
 * quien lleva los saldos; si falla, el error se muestra una vez y también se recarga.
 */
abstract class ModeloBase extends AndroidViewModel {

    protected final ClienteApi cliente;
    protected final long familiaId;
    protected final long miembroId;
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();
    private final MutableLiveData<UnaVez<String>> mensaje = new MutableLiveData<>();

    ModeloBase(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        SesionGuardada s = tfg.almacen().sesion();
        familiaId = s.familiaId;
        miembroId = s.miembroId;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    /** Textos que la vista enseña en un diálogo una sola vez (p. ej. el coste de oportunidad). */
    LiveData<UnaVez<String>> mensaje() {
        return mensaje;
    }

    abstract void cargar();

    protected void avisar(ErrorApi e) {
        aviso.setValue(new Aviso(e));
    }

    protected void mostrarMensaje(String texto) {
        if (texto != null) {
            mensaje.setValue(new UnaVez<>(texto));
        }
    }

    /** Lanza la acción y recarga al terminar. {@code alTerminar} puede ser null. */
    protected <T> void accion(Call<T> llamada, Consumer<T> alTerminar) {
        cliente.enviar(llamada, new ClienteApi.Resultado<T>() {
            @Override
            public void ok(T valor) {
                if (alTerminar != null) {
                    alTerminar.accept(valor);
                }
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                avisar(e);
                cargar();
            }
        });
    }

    /** Guarda el resultado de una de varias llamadas lanzadas a la vez y avisa a la espera. */
    static final class Recoger<T> implements ClienteApi.Resultado<T> {
        private final Espera espera;
        private final Consumer<T> guardar;

        Recoger(Espera espera, Consumer<T> guardar) {
            this.espera = espera;
            this.guardar = guardar;
        }

        @Override
        public void ok(T valor) {
            guardar.accept(valor);
            espera.ok();
        }

        @Override
        public void error(ErrorApi e) {
            espera.error(e);
        }
    }
}
