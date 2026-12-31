package es.upm.tfg.app.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.FilaVideosBinding;
import es.upm.tfg.app.databinding.ItemVideoBinding;

/**
 * Las filas de Aprende: una por nivel (y, para el hijo, la de los recomendados), cada una con sus
 * vídeos uno al lado del otro y la portada de YouTube, como en las apps de vídeo.
 */
class AdaptadorFilasVideos extends ListAdapter<AdaptadorFilasVideos.Fila, AdaptadorFilasVideos.Vista> {

    /** Una fila: su título («Nivel 2»), los temas que se aprenden y los vídeos. */
    static final class Fila {
        final String clave;
        final String titulo;
        final String temas;
        final List<Dto.Video> videos;
        /** Un nivel que el hijo aún no ha alcanzado: en gris, con candado y sin vídeos. */
        final boolean bloqueada;

        Fila(String clave, String titulo, String temas, List<Dto.Video> videos) {
            this(clave, titulo, temas, videos, false);
        }

        Fila(String clave, String titulo, String temas, List<Dto.Video> videos, boolean bloqueada) {
            this.clave = clave;
            this.titulo = titulo;
            this.temas = temas;
            this.videos = videos;
            this.bloqueada = bloqueada;
        }
    }

    private final boolean adulto;
    private final Consumer<Dto.Video> ver;
    private final Consumer<Dto.Video> opciones;
    private final RecyclerView.RecycledViewPool piscina = new RecyclerView.RecycledViewPool();

    /** {@code opciones} solo para el adulto (recomendar, poner como tarea, ocultar...). */
    AdaptadorFilasVideos(boolean adulto, Consumer<Dto.Video> ver, Consumer<Dto.Video> opciones) {
        super(new DiffUtil.ItemCallback<Fila>() {
            @Override
            public boolean areItemsTheSame(@NonNull Fila a, @NonNull Fila b) {
                return a.clave.equals(b.clave);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Fila a, @NonNull Fila b) {
                return false; // los vídeos cambian (visto, acertado, oculto): la fila de dentro hace el diff
            }
        });
        this.adulto = adulto;
        this.ver = ver;
        this.opciones = opciones;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        FilaVideosBinding b = FilaVideosBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false);
        b.videos.setLayoutManager(new LinearLayoutManager(padre.getContext(), RecyclerView.HORIZONTAL, false));
        b.videos.setRecycledViewPool(piscina);
        Videos videos = new Videos();
        b.videos.setAdapter(videos);
        return new Vista(b, videos);
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Fila f = getItem(posicion);
        v.vista.titulo.setText(f.titulo);
        v.vista.temas.setVisibility(f.temas == null || f.temas.isEmpty() ? View.GONE : View.VISIBLE);
        v.vista.temas.setText(f.temas);
        v.videos.submitList(f.videos);
        v.vista.videos.setVisibility(f.bloqueada ? View.GONE : View.VISIBLE);
        v.vista.getRoot().setAlpha(f.bloqueada ? 0.6f : 1f);
        v.vista.titulo.setCompoundDrawablesRelativeWithIntrinsicBounds(f.bloqueada ? R.drawable.ic_candado : 0, 0, 0, 0);
        v.vista.titulo.setCompoundDrawablePadding(Math.round(6 * v.vista.titulo.getResources().getDisplayMetrics().density));
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final FilaVideosBinding vista;
        final Videos videos;

        Vista(FilaVideosBinding vista, Videos videos) {
            super(vista.getRoot());
            this.vista = vista;
            this.videos = videos;
        }
    }

    // ---- Los vídeos de una fila

    private final class Videos extends ListAdapter<Dto.Video, VistaVideo> {

        Videos() {
            super(new DiffUtil.ItemCallback<Dto.Video>() {
                @Override
                public boolean areItemsTheSame(@NonNull Dto.Video a, @NonNull Dto.Video b) {
                    return a.id == b.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull Dto.Video a, @NonNull Dto.Video b) {
                    return Objects.equals(a.titulo, b.titulo) && Objects.equals(a.canal, b.canal)
                            && a.oculto == b.oculto && a.recomendado == b.recomendado && a.visto == b.visto
                            && a.acertado == b.acertado && Objects.equals(a.youtubeId, b.youtubeId);
                }
            });
        }

        @NonNull
        @Override
        public VistaVideo onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
            VistaVideo v = new VistaVideo(ItemVideoBinding.inflate(LayoutInflater.from(padre.getContext()),
                    padre, false));
            // La acción se busca al pulsar, con el vídeo que hay ahora en esa posición.
            v.vista.getRoot().setOnClickListener(x -> conVideo(v, ver));
            v.vista.opciones.setOnClickListener(x -> conVideo(v, opciones));
            if (opciones != null) {
                v.vista.getRoot().setOnLongClickListener(x -> {
                    conVideo(v, opciones);
                    return true;
                });
            }
            return v;
        }

        private void conVideo(VistaVideo v, Consumer<Dto.Video> accion) {
            int p = v.getBindingAdapterPosition();
            if (accion != null && p != RecyclerView.NO_POSITION) {
                accion.accept(getItem(p));
            }
        }

        @Override
        public void onBindViewHolder(@NonNull VistaVideo v, int posicion) {
            Dto.Video video = getItem(posicion);
            ItemVideoBinding b = v.vista;
            var c = b.getRoot().getContext();
            b.titulo.setText(video.titulo);
            String tema = video.mecanicaNombre != null ? video.mecanicaNombre : video.concepto;
            String de = video.canal != null ? video.canal : c.getString(R.string.video_de_tu_familia);
            b.canal.setText(tema == null ? de : tema + "\n" + de);
            Miniaturas.poner(b.portada, video.youtubeId);
            b.opciones.setVisibility(opciones == null ? View.GONE : View.VISIBLE);
            b.getRoot().setAlpha(video.oculto ? 0.55f : 1f);

            int insignia = 0;
            int fondo = R.color.superficie_insignia;
            if (adulto && video.oculto) {
                insignia = R.string.insignia_oculto;
            } else if (!adulto && video.acertado) {
                insignia = R.string.insignia_acertado;
                fondo = R.color.area_pg_claro;
            } else if (!adulto && video.visto && video.pregunta != null) {
                insignia = R.string.insignia_falta_pregunta;
            } else if (!adulto && video.recomendado) {
                insignia = R.string.insignia_recomendado;
                fondo = R.color.acento_claro;
            }
            b.insignia.setVisibility(insignia == 0 ? View.GONE : View.VISIBLE);
            if (insignia != 0) {
                b.insignia.setText(insignia);
                b.insignia.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c, fondo)));
            }
            String estado = insignia == 0 ? "" : ". " + c.getString(insignia);
            b.getRoot().setContentDescription(c.getString(R.string.video_descripcion, video.titulo, de) + estado);
        }
    }

    static final class VistaVideo extends RecyclerView.ViewHolder {
        final ItemVideoBinding vista;

        VistaVideo(ItemVideoBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
