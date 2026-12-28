package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemCaraBinding;
import es.upm.tfg.app.databinding.ItemHitoBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * «En la familia»: cada logro que alguien tiene, con su medalla y la cara de cada uno; en color y con
 * un tic quien ya lo tiene, en gris quien aún no. Sin puntos ni clasificación: solo se ve quién ha
 * llegado, para animarse entre hermanos.
 */
final class AdaptadorHitos extends RecyclerView.Adapter<AdaptadorHitos.Fila> {

    private List<Dto.HitoFamiliar> hitos = Collections.emptyList();
    private Map<Long, String> nombres = Collections.emptyMap();
    private Map<Long, String> avatares = Collections.emptyMap();
    /** Al tocar un logro: lleva a su medalla en la rejilla de arriba. */
    private final java.util.function.Consumer<String> alTocar;

    AdaptadorHitos(java.util.function.Consumer<String> alTocar) {
        this.alTocar = alTocar;
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemHitoBinding b;

        Fila(ItemHitoBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    /** Solo los logros que alguien tiene, primero los que tienen más. */
    static List<Dto.HitoFamiliar> conAlguien(List<Dto.HitoFamiliar> todos) {
        List<Dto.HitoFamiliar> lista = new ArrayList<>();
        for (Dto.HitoFamiliar h : todos) {
            if (h.conseguidoPor != null && !h.conseguidoPor.isEmpty()) {
                lista.add(h);
            }
        }
        lista.sort((a, b) -> Integer.compare(b.conseguidoPor.size(), a.conseguidoPor.size()));
        return lista;
    }

    @SuppressWarnings("NotifyDataSetChanged") // lista corta que llega entera de una vez
    void mostrar(List<Dto.HitoFamiliar> todos, Map<Long, String> nombres, Map<Long, String> avatares) {
        this.hitos = conAlguien(todos);
        this.nombres = nombres;
        this.avatares = avatares;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return hitos.size();
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Fila(ItemHitoBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila f, int posicion) {
        Dto.HitoFamiliar h = hitos.get(posicion);
        ItemHitoBinding b = f.b;
        Context c = b.getRoot().getContext();
        int color = ContextCompat.getColor(c, AdaptadorLogros.colores(h.logro.areaPisa)[0]);
        b.medalla.setImageResource(AdaptadorLogros.dibujo(h.logro.icono));
        b.medalla.setBackgroundTintList(ColorStateList.valueOf(color));
        b.medalla.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(c, android.R.color.white)));
        b.nombre.setText(h.logro.nombre);
        // El color de la medalla es el de su tipo; la etiqueta lo dice, como en la rejilla de arriba.
        b.area.setText(AdaptadorLogros.area(c, h.logro.areaPisa));
        b.area.setTextColor(color);
        b.area.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(c, AdaptadorLogros.colores(h.logro.areaPisa)[1])));
        b.getRoot().setOnClickListener(v -> alTocar.accept(h.logro.codigo));
        int tienen = h.conseguidoPor.size();
        int total = tienen + (h.faltan == null ? 0 : h.faltan.size());
        b.cuantos.setText(tienen == total ? c.getString(R.string.hito_todos)
                : c.getString(R.string.hito_cuantos, tienen, total));

        b.caras.removeAllViews();
        List<String> loTienen = new ArrayList<>();
        List<String> lesFalta = new ArrayList<>();
        for (Long id : h.conseguidoPor) {
            if (cara(b, id, true)) {
                loTienen.add(nombres.get(id));
            }
        }
        if (h.faltan != null) {
            for (Long id : h.faltan) {
                if (cara(b, id, false)) {
                    lesFalta.add(nombres.get(id));
                }
            }
        }
        String descripcion = h.logro.nombre + ". " + c.getString(R.string.hito_lo_tienen, String.join(", ", loTienen));
        if (!lesFalta.isEmpty()) {
            descripcion += ". " + c.getString(R.string.hito_falta, String.join(", ", lesFalta));
        }
        b.getRoot().setContentDescription(descripcion + ". " + c.getString(R.string.hito_ver_medalla));
    }

    /** Añade la cara de un miembro (si se conoce); devuelve si la ha puesto. */
    private boolean cara(ItemHitoBinding b, long id, boolean loTiene) {
        String nombre = nombres.get(id);
        if (nombre == null) {
            return false;
        }
        Context c = b.getRoot().getContext();
        ItemCaraBinding v = ItemCaraBinding.inflate(LayoutInflater.from(c), b.caras, false);
        v.avatar.setImageResource(Avatares.dibujo(avatares.get(id)));
        v.nombre.setText(nombre);
        v.tic.setVisibility(loTiene ? View.VISIBLE : View.GONE);
        if (loTiene) {
            v.avatar.clearColorFilter();
            v.avatar.setAlpha(1f);
            v.nombre.setTextColor(ContextCompat.getColor(c, R.color.tinta));
        } else {
            ColorMatrix gris = new ColorMatrix();
            gris.setSaturation(0);
            v.avatar.setColorFilter(new ColorMatrixColorFilter(gris));
            v.avatar.setAlpha(0.45f);
            v.nombre.setTextColor(ContextCompat.getColor(c, R.color.tinta_suave));
        }
        b.caras.addView(v.getRoot());
        return true;
    }
}
