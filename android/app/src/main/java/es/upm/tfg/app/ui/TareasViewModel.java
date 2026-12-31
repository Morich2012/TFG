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

/**
 * Las tareas de la familia vistas por el adulto: las de hoy de cada hijo, para aprobarlas o
 * devolverlas sin salir de la pestaña (RF-08), y todas las tareas, para crearlas (también desde
 * plantilla), cambiarlas y archivarlas (RF-06).
 */
public class TareasViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Tarea> tareas;
        final List<Dto.Miembro> hijos;
        final List<Dto.PlantillaTarea> plantillas;
        /** Las de hoy de todos los hijos. */
        final List<Dto.Asignacion> hoy;
        final boolean cargado;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Tarea> tareas, List<Dto.Miembro> hijos, List<Dto.PlantillaTarea> plantillas,
                ErrorApi error) {
            this(cargando, tareas, hijos, plantillas, Collections.emptyList(), false, error);
        }

        Estado(boolean cargando, List<Dto.Tarea> tareas, List<Dto.Miembro> hijos, List<Dto.PlantillaTarea> plantillas,
                List<Dto.Asignacion> hoy, boolean cargado, ErrorApi error) {
            this.hoy = Collections.unmodifiableList(new ArrayList<>(hoy));
            this.cargado = cargado;
            this.cargando = cargando;
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.hijos = Collections.unmodifiableList(new ArrayList<>(hijos));
            this.plantillas = Collections.unmodifiableList(new ArrayList<>(plantillas));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, tareas, hijos, plantillas, hoy, cargado, error);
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
        estado.setValue(recordado(estado.getValue()));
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
        List<Dto.Asignacion> hoy = new ArrayList<>();
        Espera espera = new Espera(4, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
                return;
            }
            Estado listo = new Estado(false, tareas, hijos, plantillas, hoy, true, null);
            recordar(listo);
            estado.setValue(listo);
        });
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new Recoger<>(espera, hoy::addAll));
        cliente.enviar(cliente.api().listarTareas(familiaId), new Recoger<>(espera, tareas::addAll));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                if (!m.esAdulto()) {
                    hijos.add(m);
                }
            }
        }));
        cliente.enviar(cliente.api().listarPlantillasTarea(familiaId), new Recoger<>(espera, plantillas::addAll));
    }

    void crear(Dto.NuevaTarea tarea) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearTarea(familiaId, tarea), null);
    }

    void editar(Dto.Tarea tarea, Dto.CambiosTarea cambios) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarTarea(familiaId, tarea.id, cambios), null);
    }

    void aprobar(Dto.Asignacion a) {
        estado.setValue(estado.getValue().conCarga(true, null));
        // La misma Idempotency-Key mientras no responda el servidor: si se pierde la respuesta, no se paga dos veces.
        String operacion = "aprobar " + a.id;
        accion(cliente.api().revisarTarea(familiaId, a.id, clave(operacion), new Dto.Revision("APROBADA", null)),
                operacion, null);
    }

    void devolver(Dto.Asignacion a, String motivo) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().revisarTarea(familiaId, a.id, java.util.UUID.randomUUID().toString(),
                new Dto.Revision("RECHAZADA", motivo)), null);
    }

    // ---- Mis plantillas (V28)

    void crearPlantilla(Dto.NuevaPlantillaTarea p) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearPlantillaTarea(familiaId, p), null);
    }

    void editarPlantilla(long id, Dto.CambiosPlantilla c) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarPlantillaTarea(familiaId, id, c), null);
    }

    void quitarPlantilla(long id) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().quitarPlantillaTarea(familiaId, id), null);
    }

    void archivar(Dto.Tarea tarea) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().archivarTarea(familiaId, tarea.id), null);
    }
}
