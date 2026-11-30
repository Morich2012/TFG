package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Datos de la pantalla del hijo: el saldo de su monedero y sus tareas de hoy. Vive mientras la
 * pantalla exista (sobrevive a girar el móvil) y siempre recarga del servidor, que es quien lleva
 * los saldos.
 */
public class HijoViewModel extends AndroidViewModel {

    /** Foto inmutable de lo que hay que pintar. */
    static final class Estado {
        final boolean cargando;
        final Long saldo;
        final List<Dto.Asignacion> tareas;
        final ErrorApi error;

        Estado(boolean cargando, Long saldo, List<Dto.Asignacion> tareas, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.error = error;
        }
    }

    private final ClienteApi cliente;
    private final long familiaId;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null, Collections.<Dto.Asignacion>emptyList(), null));
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();

    public HijoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        familiaId = tfg.almacen().sesion().familiaId;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    void cargar() {
        Estado antes = estado.getValue();
        estado.setValue(new Estado(true, antes.saldo, antes.tareas, null));
        Long[] saldo = {antes.saldo};
        List<Dto.Asignacion> tareas = new ArrayList<>(antes.tareas);
        Espera espera = new Espera(2, error -> estado.setValue(new Estado(false, saldo[0], tareas, error)));

        cliente.enviar(cliente.api().listarCuentas(familiaId), new ClienteApi.Resultado<List<Dto.Cuenta>>() {
            @Override
            public void ok(List<Dto.Cuenta> cuentas) {
                // El servidor solo devuelve al hijo sus propias cuentas; aquí se usa el monedero.
                for (Dto.Cuenta c : cuentas) {
                    if ("MONEDERO".equals(c.tipo)) {
                        saldo[0] = c.saldo;
                    }
                }
                espera.ok();
            }

            @Override
            public void error(ErrorApi e) {
                espera.error(e);
            }
        });
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new ClienteApi.Resultado<List<Dto.Asignacion>>() {
            @Override
            public void ok(List<Dto.Asignacion> lista) {
                tareas.clear();
                tareas.addAll(lista);
                espera.ok();
            }

            @Override
            public void error(ErrorApi e) {
                espera.error(e);
            }
        });
    }

    /** El hijo marca la tarea como hecha; queda a la espera de que un adulto la revise. */
    void marcarHecha(Dto.Asignacion a) {
        Estado antes = estado.getValue();
        estado.setValue(new Estado(true, antes.saldo, antes.tareas, null));
        cliente.enviar(cliente.api().marcarHecha(familiaId, a.id), new ClienteApi.Resultado<Dto.Asignacion>() {
            @Override
            public void ok(Dto.Asignacion actualizada) {
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargar(); // p. ej. ya estaba entregada desde otro móvil: se muestra lo que hay
            }
        });
    }
}
