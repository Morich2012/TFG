package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ItemHijoBinding;
import es.upm.tfg.app.ui.AdultoViewModel.ResumenHijo;

/** Una tarjeta por hijo en el inicio del adulto; al tocarla se abre su ficha. */
class AdaptadorHijos extends ListAdapter<ResumenHijo, AdaptadorHijos.Vista> {

    private final Consumer<ResumenHijo> alAbrir;

    AdaptadorHijos(Consumer<ResumenHijo> alAbrir) {
        super(new DiffUtil.ItemCallback<ResumenHijo>() {
            @Override
            public boolean areItemsTheSame(@NonNull ResumenHijo a, @NonNull ResumenHijo b) {
                return a.hijo.id == b.hijo.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull ResumenHijo a, @NonNull ResumenHijo b) {
                return false; // son pocas tarjetas: se repintan siempre
            }
        });
        this.alAbrir = alAbrir;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemHijoBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        ResumenHijo r = getItem(posicion);
        ItemHijoBinding b = v.vista;
        Context c = b.getRoot().getContext();
        b.avatar.setImageResource(Avatares.dibujo(r.hijo.avatar));
        // Lo que el hijo ha elegido en Personalizar: el marco alrededor del avatar y el emblema.
        Dto.Apariencia a = r.hijo.apariencia;
        boolean conMarco = a != null && a.marco != null;
        b.avatar.setBackground(conMarco ? Adornos.circulo(c, a.color, a.marco) : null);
        int borde = conMarco ? Math.round(5 * c.getResources().getDisplayMetrics().density) : 0;
        b.avatar.setPadding(borde, borde, borde, borde);
        String emoji = a == null ? null : Adornos.emoji(a.emblema);
        b.nombre.setText(emoji == null ? r.hijo.nombre : r.hijo.nombre + " " + emoji);
        String reto = c.getString(r.reto == null ? R.string.sin_reto
                : "ACEPTADO".equals(r.reto.estado) ? R.string.reto_en_marcha : R.string.reto_por_aceptar);
        b.nivel.setText(c.getString(R.string.hijo_nivel_reto, r.hijo.nivel == null ? 1 : r.hijo.nivel, reto));
        b.monedero.setText(Textos.numero(r.monedero));
        b.huchas.setText(Textos.numero(r.enHuchas));
        b.tarjeta.setOnClickListener(x -> alAbrir.accept(r));
        b.verFicha.setOnClickListener(x -> alAbrir.accept(r));
        b.verFicha.setContentDescription(c.getString(R.string.ver_ficha) + ", " + r.hijo.nombre);
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemHijoBinding vista;

        Vista(ItemHijoBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
