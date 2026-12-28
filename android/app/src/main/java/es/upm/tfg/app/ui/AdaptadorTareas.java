package es.upm.tfg.app.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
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

    /**
     * El último estado pintado de cada asignación. Lo que ya estaba al abrir la pantalla no se anima
     * (cada pestaña es una pantalla nueva y, si no, todos los iconos saltarían al cambiar de pestaña);
     * solo bota el icono de una tarea que cambia de estado (p. ej. de «Por hacer» a «Hecha») y aparece
     * con un saltito una tarea nueva que llega con la pantalla abierta.
     */
    private final Map<Long, String> pintado = new HashMap<>();

    @Override
    public void onCurrentListChanged(@NonNull java.util.List<Dto.Asignacion> antes,
            @NonNull java.util.List<Dto.Asignacion> ahora) {
        if (pintado.isEmpty()) {
            for (Dto.Asignacion a : ahora) {
                pintado.put(a.id, a.estado);
            }
        }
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
        IconoTarea.Icono icono = IconoTarea.de(a.titulo, a.videoId != null);
        fila.vista.icono.setImageResource(icono.dibujo);
        fila.vista.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(c, icono.color)));
        fila.vista.icono.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c, icono.fondo)));
        String antes = pintado.put(a.id, a.estado);
        if (antes == null) {
            Animar.aparecer(fila.vista.icono, posicion);
        } else if (!antes.equals(a.estado)) {
            Animar.botar(fila.vista.icono);
        }
        fila.vista.icono.setOnClickListener(Animar::menear);
        pintarEstado(fila.vista.estado, a.estado);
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

    /** El estado con su icono y color: reloj si espera revisión, tic verde si ya está cobrada. */
    private static void pintarEstado(TextView vista, String estado) {
        Context c = vista.getContext();
        vista.setText(textoEstado(c, estado));
        int dibujo;
        int color;
        switch (estado) {
            case "HECHA":
                dibujo = R.drawable.ic_reloj;
                color = R.color.area_rr;
                break;
            case "APROBADA":
                dibujo = R.drawable.ic_hecho;
                color = R.color.area_pg;
                break;
            case "CADUCADA":
                dibujo = 0;
                color = R.color.aviso;
                break;
            default:
                dibujo = 0;
                color = R.color.tinta_suave;
        }
        int tinta = ContextCompat.getColor(c, color);
        vista.setTextColor(tinta);
        Drawable d = dibujo == 0 ? null : AppCompatResources.getDrawable(c, dibujo);
        if (d != null) {
            int lado = Math.round(16 * c.getResources().getDisplayMetrics().density);
            d = DrawableCompat.wrap(d.mutate());
            DrawableCompat.setTint(d, tinta);
            d.setBounds(0, 0, lado, lado);
        }
        vista.setCompoundDrawablesRelative(d, null, null, null);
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
