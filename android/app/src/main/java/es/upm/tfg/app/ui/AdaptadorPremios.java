package es.upm.tfg.app.ui;

import java.util.Objects;
import java.util.function.Consumer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemPremioAdultoBinding;
import es.upm.tfg.app.datos.Dto;

/** Los premios a la venta en la tienda del adulto, en cuadrícula de dos columnas. */
final class AdaptadorPremios extends ListAdapter<Dto.Recompensa, AdaptadorPremios.Fila> {

    private final Consumer<Dto.Recompensa> alTocar;

    AdaptadorPremios(Consumer<Dto.Recompensa> alTocar) {
        super(new DiffUtil.ItemCallback<Dto.Recompensa>() {
            @Override
            public boolean areItemsTheSame(@NonNull Dto.Recompensa a, @NonNull Dto.Recompensa b) {
                return a.id == b.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Dto.Recompensa a, @NonNull Dto.Recompensa b) {
                return a.precio == b.precio && a.suscripcion == b.suscripcion && Objects.equals(a.nombre, b.nombre)
                        && Objects.equals(a.icono, b.icono) && Objects.equals(a.existencias, b.existencias);
            }
        });
        this.alTocar = alTocar;
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemPremioAdultoBinding vista;

        Fila(ItemPremioAdultoBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Fila(ItemPremioAdultoBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila fila, int posicion) {
        Dto.Recompensa r = getItem(posicion);
        Context c = fila.vista.getRoot().getContext();
        fila.vista.icono.setImageResource(Iconos.dibujo(r.icono, r.tipo));
        fila.vista.nombre.setText(r.nombre);
        fila.vista.precio.setText(r.suscripcion ? c.getString(R.string.precio_semanal, Textos.numero(r.precio))
                : Textos.numero(r.precio));
        String quedan = r.existencias == null ? c.getString(R.string.premio_sin_limite)
                : c.getResources().getQuantityString(R.plurals.quedan_tienda, r.existencias, r.existencias);
        fila.vista.detalle.setText(quedan);
        fila.vista.tarjeta.setContentDescription(c.getString(R.string.premio_descripcion, r.nombre,
                r.suscripcion ? c.getString(R.string.precio_semanal, Textos.monedas(c, r.precio)) : Textos.monedas(c, r.precio),
                quedan));
        fila.vista.tarjeta.setOnClickListener(v -> alTocar.accept(r));
    }
}
