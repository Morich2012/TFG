package es.upm.tfg.app.ui;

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

/** Saldo del monedero de cada hijo. */
class AdaptadorMonederos extends ListAdapter<Fila<Dto.Cuenta>, AdaptadorMonederos.Vista> {

    AdaptadorMonederos() {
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
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemMonederoBinding vista;

        Vista(ItemMonederoBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
