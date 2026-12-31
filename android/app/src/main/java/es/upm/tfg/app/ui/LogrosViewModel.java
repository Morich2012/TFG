package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Logros de un hijo (RF-22, RF-23): su progreso, de dónde salen sus puntos y los hitos de la
 * familia (RF-43), con los nombres de cada miembro para decir quién tiene cada logro.
 */
public class LogrosViewModel extends ModeloBase {

    /** Últimos eventos de experiencia que se enseñan. */
    /** Los últimos puntos que se cuentan en el resumen por tipo (lo máximo que da una página). */
    static final int EVENTOS = 100;

    static final class Estado {
        final boolean cargando;
        final Dto.Progreso progreso;
        final List<Dto.EventoExperiencia> eventos;
        final List<Dto.HitoFamiliar> hitos;
        final Map<Long, String> nombres;
        /** Avatar de cada miembro, para «En la familia». */
        final Map<Long, String> avatares;
        /** Sus mecánicas, para decir qué se abre en el nivel siguiente. */
        final List<Dto.MecanicaMiembro> mecanicas;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Progreso progreso, List<Dto.EventoExperiencia> eventos,
                List<Dto.HitoFamiliar> hitos, Map<Long, String> nombres, Map<Long, String> avatares,
                List<Dto.MecanicaMiembro> mecanicas, ErrorApi error) {
            this.cargando = cargando;
            this.mecanicas = Collections.unmodifiableList(new ArrayList<>(mecanicas));
            this.progreso = progreso;
            this.eventos = Collections.unmodifiableList(new ArrayList<>(eventos));
            this.hitos = Collections.unmodifiableList(new ArrayList<>(hitos));
            this.nombres = Collections.unmodifiableMap(new HashMap<>(nombres));
            this.avatares = Collections.unmodifiableMap(new HashMap<>(avatares));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, progreso, eventos, hitos, nombres, avatares, mecanicas, error);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null,
            Collections.emptyList(), Collections.emptyList(), Collections.emptyMap(), Collections.emptyMap(),
            Collections.emptyList(), null));
    private long hijoId;

    public LogrosViewModel(@NonNull Application app) {
        super(app);
        hijoId = miembroId;
    }

    /** El hijo del que se ven los logros; por defecto, el de la sesión. */
    void hijo(long id) {
        hijoId = id;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Dto.Progreso[] progreso = {null};
        List<Dto.EventoExperiencia> eventos = new ArrayList<>();
        List<Dto.HitoFamiliar> hitos = new ArrayList<>();
        Map<Long, String> nombres = new HashMap<>();
        Map<Long, String> avatares = new HashMap<>();
        List<Dto.MecanicaMiembro> mecanicas = new ArrayList<>();
        Espera espera = new Espera(5, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, progreso[0], eventos, hitos, nombres, avatares, mecanicas, null));
            }
        });
        cliente.enviar(cliente.api().obtenerProgreso(familiaId, hijoId), new Recoger<>(espera, p -> progreso[0] = p));
        cliente.enviar(cliente.api().historialExperiencia(familiaId, hijoId, 0, EVENTOS),
                new Recoger<>(espera, p -> eventos.addAll(p.contenido)));
        cliente.enviar(cliente.api().hitosFamilia(familiaId), new Recoger<>(espera, hitos::addAll));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, hijoId), new Recoger<>(espera, mecanicas::addAll));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                nombres.put(m.id, m.nombre);
                avatares.put(m.id, m.avatar);
            }
        }));
    }
}
