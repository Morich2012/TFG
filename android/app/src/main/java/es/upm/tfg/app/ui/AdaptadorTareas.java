package es.upm.tfg.app.ui;

import java.util.Objects;
import java.util.function.Consumer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ItemTareaBinding;

/** Lista de tareas del hijo. Cada fila se identifica por el id de la asignación. */
class AdaptadorTareas extends ListAdapter<Dto.Asignacion, AdaptadorTareas.Fila> {

    private final Consumer<Dto.Asignacion> alMarcarHecha;

    AdaptadorTareas(Consumer<Dto.Asignacion> alMarcarHecha) {
        super(new DiffUtil.ItemCallback<Dto.Asignacion>() {
            @Override
            public boolean areItemsTheSame(@NonNull Dto.Asignacion a, @NonNull Dto.Asignacion b) {
                return a.id == b.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Dto.Asignacion a, @NonNull Dto.Asignacion b) {
                return Objects.equals(a.estado, b.estado) && Objects.equals(a.comentario, b.comentario)
                        && Objects.equals(a.titulo, b.titulo) && a.recompensa == b.recompensa;
            }
        });
        this.alMarcarHecha = alMarcarHecha;
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Fila(ItemTareaBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila fila, int posicion) {
        Dto.Asignacion a = getItem(posicion);
        Context c = fila.vista.getRoot().getContext();
        fila.vista.titulo.setText(a.titulo);
        fila.vista.recompensa.setText(c.getString(R.string.recompensa, a.recompensa));
        fila.vista.estado.setText(textoEstado(c, a.estado));
        boolean pendiente = "PENDIENTE".equals(a.estado);
        boolean devuelta = pendiente && a.comentario != null;
        fila.vista.comentario.setVisibility(devuelta ? View.VISIBLE : View.GONE);
        fila.vista.comentario.setText(devuelta ? c.getString(R.string.devuelta, a.comentario) : null);
        fila.vista.hecha.setVisibility(pendiente ? View.VISIBLE : View.GONE);
        if (a.videoId != null) {
            // Tarea de ver un vídeo: se entrega sola al acertar su pregunta en Aprende.
            fila.vista.hecha.setText(R.string.tarea_ver_video);
            fila.vista.hecha.setOnClickListener(v -> VideoActivity.abrir(c, a.videoId));
        } else {
            fila.vista.hecha.setText(R.string.hecha);
            fila.vista.hecha.setOnClickListener(v -> alMarcarHecha.accept(a));
        }
    }

    static String textoEstado(Context c, String estado) {
        switch (estado) {
            case "HECHA":
                return c.getString(R.string.estado_hecha);
            case "APROBADA":
                return c.getString(R.string.estado_aprobada);
            case "CADUCADA":
                return c.getString(R.string.estado_caducada);
            default:
                return c.getString(R.string.estado_pendiente);
        }
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemTareaBinding vista;

        Fila(ItemTareaBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
