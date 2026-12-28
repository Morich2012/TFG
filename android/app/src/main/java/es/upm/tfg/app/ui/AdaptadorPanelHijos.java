package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemHijoNuevoBinding;
import es.upm.tfg.app.databinding.ItemHijoPanelBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.Resumenes;
import es.upm.tfg.app.ui.AdultoViewModel.ResumenHijo;

/**
 * Las tarjetas grandes del inicio del adulto, una por hijo, que se deslizan de lado; la última es
 * para añadir un hijo. Cada una ocupa casi todo el ancho, para que asome la siguiente.
 */
final class AdaptadorPanelHijos extends ListAdapter<ResumenHijo, RecyclerView.ViewHolder> {

    interface Acciones {
        void abrir(ResumenHijo r);

        void revisar(ResumenHijo r);

        void anadir();
    }

    private static final int HIJO = 0;
    private static final int NUEVO = 1;

    private final Acciones acciones;
    private final String[] etapas;

    AdaptadorPanelHijos(Context c, Acciones acciones) {
        super(new DiffUtil.ItemCallback<ResumenHijo>() {
            @Override
            public boolean areItemsTheSame(@NonNull ResumenHijo a, @NonNull ResumenHijo b) {
                return a.hijo.id == b.hijo.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull ResumenHijo a, @NonNull ResumenHijo b) {
                return a.monedero == b.monedero && a.hoyHechas == b.hoyHechas && a.hoyTotal == b.hoyTotal
                        && a.porRevisar == b.porRevisar && java.util.Objects.equals(a.hijo.nivel, b.hijo.nivel)
                        && java.util.Objects.equals(a.hijo.nombre, b.hijo.nombre)
                        && java.util.Objects.equals(a.hijo.avatar, b.hijo.avatar)
                        && (a.hucha == null ? b.hucha == null : b.hucha != null && a.hucha.id == b.hucha.id
                                && a.hucha.saldo == b.hucha.saldo);
            }
        });
        this.acciones = acciones;
        this.etapas = c.getResources().getStringArray(R.array.opciones_etapa);
    }

    /** Hasta que llegan los datos no se enseña nada (ni siquiera la tarjeta de añadir). */
    private boolean listo;

    void poner(java.util.List<ResumenHijo> hijos, boolean cargado, Runnable alTerminar) {
        if (listo != cargado) {
            int cuantas = super.getItemCount() + 1;
            listo = cargado;
            if (listo) {
                notifyItemRangeInserted(0, cuantas);
            } else {
                notifyItemRangeRemoved(0, cuantas);
            }
        }
        submitList(hijos, alTerminar);
    }

    @Override
    public int getItemCount() {
        return listo ? super.getItemCount() + 1 : 0;
    }

    @Override
    public int getItemViewType(int posicion) {
        return posicion < super.getItemCount() ? HIJO : NUEVO;
    }

    private static final class Fila extends RecyclerView.ViewHolder {
        final androidx.viewbinding.ViewBinding b;

        Fila(androidx.viewbinding.ViewBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        LayoutInflater i = LayoutInflater.from(padre.getContext());
        return new Fila(tipo == HIJO ? ItemHijoPanelBinding.inflate(i, padre, false)
                : ItemHijoNuevoBinding.inflate(i, padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder fila, int posicion) {
        androidx.viewbinding.ViewBinding vb = ((Fila) fila).b;
        // Casi todo el ancho: asoma un trozo de la siguiente tarjeta, que invita a deslizar. Si solo
        // está la de añadir, ocupa todo.
        View padre = (View) fila.itemView.getParent();
        ViewGroup.LayoutParams lp = vb.getRoot().getLayoutParams();
        int margen = Math.round(48 * vb.getRoot().getResources().getDisplayMetrics().density);
        int ancho = padre == null || padre.getWidth() == 0 ? vb.getRoot().getResources().getDisplayMetrics().widthPixels
                : padre.getWidth();
        lp.width = getItemCount() == 1 ? ViewGroup.LayoutParams.MATCH_PARENT : ancho - margen;
        vb.getRoot().setLayoutParams(lp);
        if (vb instanceof ItemHijoNuevoBinding n) {
            n.anadirHijo.setOnClickListener(v -> acciones.anadir());
            return;
        }
        ItemHijoPanelBinding b = (ItemHijoPanelBinding) vb;
        ResumenHijo r = getItem(posicion);
        Context c = b.getRoot().getContext();
        b.avatar.setImageResource(Avatares.dibujo(r.hijo.avatar));
        Dto.Apariencia a = r.hijo.apariencia;
        String emoji = a == null ? null : Adornos.emoji(a.emblema);
        b.nombre.setText(emoji == null ? r.hijo.nombre : r.hijo.nombre + " " + emoji);
        int etapa = r.hijo.etapa == null ? 1 : Math.max(1, Math.min(etapas.length - 1, r.hijo.etapa));
        String nombreEtapa = etapas[etapa].replaceFirst("^\\d+ · ", "");
        b.nivel.setText(c.getString(R.string.panel_nivel, r.hijo.nivel == null ? 1 : r.hijo.nivel, nombreEtapa));
        b.monedero.setText(Textos.numero(r.monedero));
        String hucha;
        if (r.hucha == null) {
            b.huchaNombre.setText(R.string.panel_sin_hucha);
            b.huchaPorcentaje.setText(R.string.sin_dato);
            b.huchaBarra.setProgress(0);
            hucha = c.getString(R.string.panel_sin_hucha);
        } else {
            int p = Resumenes.porcentaje(r.hucha);
            b.huchaNombre.setText(r.hucha.nombre);
            b.huchaPorcentaje.setText(c.getString(R.string.porcentaje, p));
            b.huchaBarra.setProgressCompat(p, false);
            hucha = c.getString(R.string.panel_hucha_descripcion, r.hucha.nombre, p);
        }
        b.hoyCifra.setText(c.getString(R.string.panel_hoy_cifra, r.hoyHechas, r.hoyTotal));
        b.hoyAnillo.setProgressCompat(r.hoyTotal == 0 ? 0 : r.hoyHechas * 100 / r.hoyTotal, false);
        boolean revisar = r.porRevisar > 0;
        b.revisar.setText(revisar ? c.getResources().getQuantityString(R.plurals.panel_por_revisar, r.porRevisar,
                r.porRevisar) : c.getString(R.string.panel_todo_revisado));
        int tinta = ContextCompat.getColor(c, revisar ? R.color.resalte_tinta : R.color.reto_superado);
        b.revisar.setTextColor(tinta);
        b.revisar.setIconTint(ColorStateList.valueOf(tinta));
        b.revisar.setIconResource(revisar ? R.drawable.ic_flecha : R.drawable.ic_hecho);
        b.revisar.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c,
                revisar ? R.color.acento_claro : R.color.area_pg_claro)));
        b.revisar.setClickable(revisar);
        b.revisar.setOnClickListener(revisar ? v -> acciones.revisar(r) : null);
        b.tarjeta.setOnClickListener(v -> acciones.abrir(r));
        b.tarjeta.setContentDescription(c.getString(R.string.panel_descripcion, b.nombre.getText(), b.nivel.getText(),
                Textos.monedas(c, r.monedero), hucha, r.hoyHechas, r.hoyTotal));
    }
}
