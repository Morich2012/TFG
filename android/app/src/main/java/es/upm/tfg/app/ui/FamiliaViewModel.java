package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Pestaña Familia del adulto: los miembros y el alta de hijos. */
public class FamiliaViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Miembro> miembros;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Miembro> miembros, ErrorApi error) {
            this.cargando = cargando;
            this.miembros = Collections.unmodifiableList(new ArrayList<>(miembros));
            this.error = error;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, Collections.emptyList(), null));
    private final MutableLiveData<UnaVez<Dto.CodigoAcceso>> invitacion = new MutableLiveData<>();

    public FamiliaViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    long yo() {
        return miembroId;
    }

    @Override
    void cargar() {
        estado.setValue(new Estado(true, estado.getValue().miembros, null));
        List<Dto.Miembro> miembros = new ArrayList<>();
        Espera espera = new Espera(1, error -> estado.setValue(error != null
                ? new Estado(false, estado.getValue().miembros, error)
                : new Estado(false, miembros, null)));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros::addAll));
    }

    /** Código de invitación recién generado, para enseñarlo una vez. */
    LiveData<UnaVez<Dto.CodigoAcceso>> invitacion() {
        return invitacion;
    }

    void invitarAdulto() {
        cliente.enviar(cliente.api().invitarAdulto(familiaId), new ClienteApi.Resultado<Dto.CodigoAcceso>() {
            @Override
            public void ok(Dto.CodigoAcceso c) {
                invitacion.setValue(new UnaVez<>(c));
            }

            @Override
            public void error(ErrorApi e) {
                avisar(e);
            }
        });
    }

    void altaHijo(String nombre, Integer anio, String avatar) {
        accion(cliente.api().altaHijo(familiaId, new Dto.AltaHijo(nombre, avatar, anio, true)), null);
    }
}
