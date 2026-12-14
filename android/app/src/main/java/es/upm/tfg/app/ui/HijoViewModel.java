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
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Datos de la pantalla del hijo: el saldo de su monedero, sus tareas de hoy, su nivel y qué
 * mecánicas tiene desbloqueadas (RF-25). Vive mientras la pantalla exista (sobrevive a girar el
 * móvil) y siempre recarga del servidor, que es quien lleva los saldos.
 */
public class HijoViewModel extends AndroidViewModel {

    /** Foto inmutable de lo que hay que pintar. */
    static final class Estado {
        final boolean cargando;
        final Long saldo;
        final boolean tieneHuchas;
        final List<Dto.Asignacion> tareas;
        /** null hasta que llega. */
        final Dto.Progreso progreso;
        /** null hasta que llega: mientras, la app no bloquea nada (el servidor decide). */
        final List<Dto.MecanicaMiembro> mecanicas;
        /** null si no tiene paga. */
        final Dto.ReglaPaga paga;
        final ErrorApi error;

        Estado(boolean cargando, Long saldo, boolean tieneHuchas, List<Dto.Asignacion> tareas, Dto.Progreso progreso,
                List<Dto.MecanicaMiembro> mecanicas, Dto.ReglaPaga paga, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.tieneHuchas = tieneHuchas;
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.progreso = progreso;
            this.mecanicas = mecanicas == null ? null : Collections.unmodifiableList(new ArrayList<>(mecanicas));
            this.paga = paga;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, tieneHuchas, tareas, progreso, mecanicas, paga, error);
        }
    }

    private final ClienteApi cliente;
    private final long familiaId;
    private final long miembroId;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, null, false, Collections.<Dto.Asignacion>emptyList(), null, null, null, null));
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();

    public HijoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        SesionGuardada s = tfg.almacen().sesion();
        familiaId = s.familiaId;
        miembroId = s.miembroId;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    void cargar() {
        Estado antes = estado.getValue();
        estado.setValue(antes.conCarga(true, null));
        Long[] saldo = {antes.saldo};
        boolean[] tieneHuchas = {antes.tieneHuchas};
        List<Dto.Asignacion> tareas = new ArrayList<>(antes.tareas);
        Dto.Progreso[] progreso = {antes.progreso};
        List<Dto.MecanicaMiembro> mecanicas = antes.mecanicas == null ? null : new ArrayList<>(antes.mecanicas);
        List<Dto.MecanicaMiembro> nuevas = new ArrayList<>();
        boolean[] llegaronMecanicas = {false};
        Dto.ReglaPaga[] paga = {antes.paga};
        Espera espera = new Espera(5, error -> estado.setValue(new Estado(false, saldo[0], tieneHuchas[0], tareas,
                progreso[0], llegaronMecanicas[0] ? nuevas : mecanicas, paga[0], error)));

        cliente.enviar(cliente.api().obtenerPaga(familiaId, miembroId),
                new ModeloBase.RecogerOpcional<>(espera, p -> paga[0] = p));

        cliente.enviar(cliente.api().listarCuentas(familiaId), new ModeloBase.Recoger<>(espera, cuentas -> {
            // El servidor solo devuelve al hijo sus propias cuentas.
            tieneHuchas[0] = false;
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    tieneHuchas[0] = true;
                }
            }
        }));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new ModeloBase.Recoger<>(espera, lista -> {
            tareas.clear();
            tareas.addAll(lista);
        }));
        cliente.enviar(cliente.api().obtenerProgreso(familiaId, miembroId),
                new ModeloBase.Recoger<>(espera, p -> progreso[0] = p));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new ModeloBase.Recoger<>(espera, lista -> {
            nuevas.addAll(lista);
            llegaronMecanicas[0] = true;
        }));
    }

    /** El hijo marca la tarea como hecha; queda a la espera de que un adulto la revise. */
    void marcarHecha(Dto.Asignacion a) {
        estado.setValue(estado.getValue().conCarga(true, null));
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
