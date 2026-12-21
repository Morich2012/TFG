package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Las tareas de la familia vistas por el adulto: crearlas (también desde plantilla) y archivarlas (RF-06). */
public class TareasViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Tarea> tareas;
        final List<Dto.Miembro> hijos;
        final List<Dto.PlantillaTarea> plantillas;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Tarea> tareas, List<Dto.Miembro> hijos, List<Dto.PlantillaTarea> plantillas,
                ErrorApi error) {
            this.cargando = cargando;
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.hijos = Collections.unmodifiableList(new ArrayList<>(hijos));
            this.plantillas = Collections.unmodifiableList(new ArrayList<>(plantillas));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, tareas, hijos, plantillas, error);
        }

        String nombre(long id) {
            for (Dto.Miembro m : hijos) {
                if (m.id == id) {
                    return m.nombre;
                }
            }
            return "#" + id;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false,
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null));

    public TareasViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Tarea> tareas = new ArrayList<>();
        List<Dto.Miembro> hijos = new ArrayList<>();
        List<Dto.PlantillaTarea> plantillas = new ArrayList<>();
        Espera espera = new Espera(3, error -> estado.setValue(error != null
                ? estado.getValue().conCarga(false, error)
                : new Estado(false, tareas, hijos, plantillas, null)));
        cliente.enviar(cliente.api().listarTareas(familiaId), new Recoger<>(espera, tareas::addAll));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                if (!m.esAdulto()) {
                    hijos.add(m);
                }
            }
        }));
        cliente.enviar(cliente.api().plantillasTareas(), new Recoger<>(espera, plantillas::addAll));
    }

    void crear(Dto.NuevaTarea tarea) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearTarea(familiaId, tarea), null);
    }

    void editar(Dto.Tarea tarea, Dto.CambiosTarea cambios) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarTarea(familiaId, tarea.id, cambios), null);
    }

    void archivar(Dto.Tarea tarea) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().archivarTarea(familiaId, tarea.id), null);
    }
}
