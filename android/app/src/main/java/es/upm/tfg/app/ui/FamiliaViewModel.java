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

/** Pestaña Familia del adulto: el nombre de la familia, los miembros, el alta de hijos, invitar a un adulto y vincular el móvil de un hijo. */
public class FamiliaViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Miembro> miembros;
        /** null hasta que llega. */
        final String nombreFamilia;
        final boolean cargado;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Miembro> miembros, String nombreFamilia, boolean cargado, ErrorApi error) {
            this.cargando = cargando;
            this.nombreFamilia = nombreFamilia;
            this.cargado = cargado;
            this.miembros = Collections.unmodifiableList(new ArrayList<>(miembros));
            this.error = error;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, Collections.emptyList(), null, false, null));
    private final MutableLiveData<UnaVez<Dto.CodigoAcceso>> invitacion = new MutableLiveData<>();
    /** Código para vincular el móvil de un hijo, con el nombre del hijo, para enseñarlo una vez. */
    private final MutableLiveData<UnaVez<Object[]>> codigoHijo = new MutableLiveData<>();

    public FamiliaViewModel(@NonNull Application app) {
        super(app);
        // Al volver a la pestaña se ve lo de la última vez mientras recarga, no una pantalla vacía.
        estado.setValue(recordado(estado.getValue()));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    long yo() {
        return miembroId;
    }

    @Override
    void cargar() {
        Estado antes = estado.getValue();
        estado.setValue(new Estado(true, antes.miembros, antes.nombreFamilia, antes.cargado, null));
        List<Dto.Miembro> miembros = new ArrayList<>();
        String[] nombre = {null};
        Espera espera = new Espera(2, error -> {
            Estado e = estado.getValue();
            if (error != null) {
                estado.setValue(new Estado(false, e.miembros, e.nombreFamilia, e.cargado, error));
                return;
            }
            Estado listo = new Estado(false, miembros, nombre[0], true, null);
            recordar(listo);
            estado.setValue(listo);
        });
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros::addAll));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> nombre[0] = f.nombre));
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

    LiveData<UnaVez<Object[]>> codigoHijo() {
        return codigoHijo;
    }

    void vincular(Dto.Miembro hijo) {
        cliente.enviar(cliente.api().generarCodigoVinculacion(familiaId, hijo.id), new ClienteApi.Resultado<Dto.CodigoAcceso>() {
            @Override
            public void ok(Dto.CodigoAcceso c) {
                codigoHijo.setValue(new UnaVez<>(new Object[] {hijo.nombre, c}));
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
