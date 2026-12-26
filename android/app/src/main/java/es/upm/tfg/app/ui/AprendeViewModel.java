package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Vídeos de Aprende. El hijo ve los suyos y responde sus preguntas; el adulto los ve todos, añade
 * los suyos, oculta los que no quiere, los recomienda a un hijo o los pone como tarea.
 */
public class AprendeViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Video> videos;
        /** Solo para el adulto: sus hijos, para recomendar y poner tareas. */
        final List<Dto.Miembro> hijos;
        /** Solo para el adulto: el catálogo de mecánicas, para elegir el tema de un vídeo nuevo. */
        final List<Dto.MecanicaMiembro> mecanicas;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Video> videos, List<Dto.Miembro> hijos, List<Dto.MecanicaMiembro> mecanicas,
                ErrorApi error) {
            this.cargando = cargando;
            this.videos = videos;
            this.hijos = hijos;
            this.mecanicas = mecanicas;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, videos, hijos, mecanicas, error);
        }

        Dto.Video video(long id) {
            for (Dto.Video v : videos) {
                if (v.id == id) {
                    return v;
                }
            }
            return null;
        }
    }

    final boolean adulto;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null));

    public AprendeViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        @SuppressWarnings("unchecked")
        List<Dto.Video>[] videos = new List[] {null};
        List<Dto.Miembro> hijos = new ArrayList<>();
        List<Dto.MecanicaMiembro> mecanicas = new ArrayList<>();
        Espera espera = new Espera(adulto ? 3 : 1, error -> estado.setValue(new Estado(false,
                videos[0] == null ? estado.getValue().videos : videos[0],
                adulto ? hijos : Collections.emptyList(), mecanicas, error)));
        cliente.enviar(cliente.api().listarVideos(familiaId, null), new Recoger<>(espera, v -> videos[0] = v));
        if (adulto) {
            cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new Recoger<>(espera, ms -> {
                for (Dto.MecanicaMiembro m : ms) {
                    if (!"NO_DISPONIBLE".equals(m.estado)) {
                        mecanicas.add(m);
                    }
                }
            }));
            cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, ms -> {
                for (Dto.Miembro m : ms) {
                    if (!m.esAdulto()) {
                        hijos.add(m);
                    }
                }
            }));
        }
    }

    /** El hijo ha visto el vídeo y responde (null: solo lo ha visto). */
    void ver(Dto.Video v, String respuesta, Consumer<Dto.Visualizacion> alTerminar) {
        accion(cliente.api().verVideo(familiaId, v.id, new Dto.RespuestaVideo(respuesta)), alTerminar);
    }

    void anadir(Dto.NuevoVideo v) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().anadirVideo(familiaId, v),
                x -> mostrarMensaje(getApplication().getString(R.string.video_anadido, x.titulo)));
    }

    void ocultar(Dto.Video v, boolean oculto) {
        accion(cliente.api().ocultarVideo(familiaId, v.id, new Dto.VideoOculto(oculto)), null);
    }

    void borrar(Dto.Video v) {
        accion(cliente.api().borrarVideo(familiaId, v.id), null);
    }

    void recomendar(Dto.Video v, Dto.Miembro hijo) {
        accion(cliente.api().recomendarVideo(familiaId, v.id, hijo.id),
                x -> mostrarMensaje(getApplication().getString(R.string.video_recomendado_a, hijo.nombre)));
    }

    /** Tarea única de ver el vídeo para los hijos elegidos; se entrega sola al acertar su pregunta. */
    void ponerTarea(Dto.Video v, List<Long> hijos, long recompensa) {
        String titulo = getApplication().getString(R.string.tarea_video_titulo, v.titulo);
        if (titulo.length() > 80) { // el máximo del título de una tarea
            titulo = titulo.substring(0, 79) + "…";
        }
        Dto.NuevaTarea t = new Dto.NuevaTarea(titulo, recompensa, "UNICA", null, hijos, null);
        t.videoId = v.id;
        accion(cliente.api().crearTarea(familiaId, t),
                x -> mostrarMensaje(getApplication().getString(R.string.video_tarea_creada)));
    }
}
