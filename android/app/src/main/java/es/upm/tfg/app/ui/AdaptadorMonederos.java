package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ItemMonederoBinding;
import es.upm.tfg.app.ui.AdultoViewModel.Fila;

/** Cada hijo con el saldo de su monedero y el botón para vincular su móvil. Al tocarlo se abre su ficha. */
class AdaptadorMonederos extends ListAdapter<Fila<Dto.Cuenta>, AdaptadorMonederos.Vista> {

    private final Consumer<Fila<Dto.Cuenta>> alVincular;
    private final Consumer<Fila<Dto.Cuenta>> alAbrir;

    AdaptadorMonederos(Consumer<Fila<Dto.Cuenta>> alVincular, Consumer<Fila<Dto.Cuenta>> alAbrir) {
        super(new DiffUtil.ItemCallback<Fila<Dto.Cuenta>>() {
            @Override
            public boolean areItemsTheSame(@NonNull Fila<Dto.Cuenta> a, @NonNull Fila<Dto.Cuenta> b) {
                return a.dato.id == b.dato.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Fila<Dto.Cuenta> a, @NonNull Fila<Dto.Cuenta> b) {
                return a.dato.saldo == b.dato.saldo && a.nombreHijo.equals(b.nombreHijo);
            }
        });
        this.alVincular = alVincular;
        this.alAbrir = alAbrir;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemMonederoBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Fila<Dto.Cuenta> f = getItem(posicion);
        v.vista.nombre.setText(f.nombreHijo);
        v.vista.saldo.setText(Textos.monedas(v.vista.getRoot().getContext(), f.dato.saldo));
        v.vista.vincular.setOnClickListener(x -> alVincular.accept(f));
        v.vista.getRoot().setOnClickListener(x -> alAbrir.accept(f));
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemMonederoBinding vista;

        Vista(ItemMonederoBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
