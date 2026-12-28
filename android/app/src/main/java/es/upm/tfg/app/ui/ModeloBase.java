package es.upm.tfg.app.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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
    /** Idempotency-Key de cada operación que aún no ha recibido respuesta del servidor. */
    private final Map<String, String> claves = new HashMap<>();

    ModeloBase(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        SesionGuardada s = tfg.almacen().sesion();
        familiaId = s.familiaId;
        miembroId = s.miembroId;
    }

    /**
     * Lo último que cargó cada pantalla de este miembro. Al volver a una pestaña se crea un ViewModel
     * nuevo; con esto arranca con los datos de la vez anterior mientras recarga, en vez de enseñar
     * «0 bellotas» o «sin interés» durante un momento.
     */
    private static final Map<String, Object> RECUERDOS = new HashMap<>();

    private String claveRecuerdo() {
        return getClass().getSimpleName() + "-" + familiaId + "-" + miembroId;
    }

    /** Guarda el estado recién cargado (sin errores) para la próxima vez. */
    protected void recordar(Object estado) {
        synchronized (RECUERDOS) {
            RECUERDOS.put(claveRecuerdo(), estado);
        }
    }

    /** Si ya hay datos de verdad de esta pantalla (de la última vez o de esta carga). */
    boolean conDatos() {
        synchronized (RECUERDOS) {
            return RECUERDOS.containsKey(claveRecuerdo());
        }
    }

    /** El estado que se guardó la última vez para esta pantalla y este miembro, o {@code vacio}. */
    @SuppressWarnings("unchecked")
    protected <T> T recordado(T vacio) {
        synchronized (RECUERDOS) {
            Object e = RECUERDOS.get(claveRecuerdo());
            return e == null || e.getClass() != vacio.getClass() ? vacio : (T) e;
        }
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

    /**
     * Clave de idempotencia para una operación concreta (p. ej. "aportar 20 a la hucha 3"). Se
     * repite mientras el servidor no haya respondido: si se cortó la red, el reintento lleva la misma
     * clave y el servidor no la ejecuta dos veces. En cuanto responde (bien o con un error), se olvida,
     * para que la siguiente operación igual sea una nueva.
     */
    protected String clave(String operacion) {
        return claves.computeIfAbsent(operacion, o -> UUID.randomUUID().toString());
    }

    /** Lanza la acción y recarga al terminar. {@code alTerminar} puede ser null. */
    protected <T> void accion(Call<T> llamada, Consumer<T> alTerminar) {
        accion(llamada, null, alTerminar);
    }

    /**
     * Para cambiar el texto de un error según quién lo lee: el servidor habla al hijo («Faltan 80
     * monedas»), pero a veces el que actúa es el adulto. Por defecto, el texto del servidor.
     */
    protected ErrorApi explicar(String operacion, ErrorApi e) {
        return e;
    }

    /** Igual, olvidando la clave de {@code operacion} cuando el servidor responde. */
    protected <T> void accion(Call<T> llamada, String operacion, Consumer<T> alTerminar) {
        cliente.enviar(llamada, new ClienteApi.Resultado<T>() {
            @Override
            public void ok(T valor) {
                claves.remove(operacion);
                if (alTerminar != null) {
                    alTerminar.accept(valor);
                }
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                if (!ErrorApi.SIN_CONEXION.equals(e.codigo())) {
                    claves.remove(operacion);
                }
                avisar(explicar(operacion, e));
                cargar();
            }
        });
    }

    /**
     * Como {@link Recoger}, para lo que puede no existir aún (una regla sin configurar): un 404
     * NO_ENCONTRADO guarda null en lugar de ser un error.
     */
    static final class RecogerOpcional<T> implements ClienteApi.Resultado<T> {
        private final Espera espera;
        private final Consumer<T> guardar;

        RecogerOpcional(Espera espera, Consumer<T> guardar) {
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
            if ("NO_ENCONTRADO".equals(e.codigo())) {
                guardar.accept(null);
                espera.ok();
            } else {
                espera.error(e);
            }
        }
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
