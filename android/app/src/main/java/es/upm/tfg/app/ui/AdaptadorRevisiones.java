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
import es.upm.tfg.app.databinding.ItemRevisionBinding;
import es.upm.tfg.app.ui.AdultoViewModel.Fila;

/** Tareas entregadas que esperan a que un adulto las apruebe o las devuelva. */
class AdaptadorRevisiones extends ListAdapter<Fila<Dto.Asignacion>, AdaptadorRevisiones.Vista> {

    private final Consumer<Dto.Asignacion> alAprobar;
    private final Consumer<Dto.Asignacion> alDevolver;

    AdaptadorRevisiones(Consumer<Dto.Asignacion> alAprobar, Consumer<Dto.Asignacion> alDevolver) {
        super(new DiffUtil.ItemCallback<Fila<Dto.Asignacion>>() {
            @Override
            public boolean areItemsTheSame(@NonNull Fila<Dto.Asignacion> a, @NonNull Fila<Dto.Asignacion> b) {
                return a.dato.id == b.dato.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Fila<Dto.Asignacion> a, @NonNull Fila<Dto.Asignacion> b) {
                return a.dato.recompensa == b.dato.recompensa && a.nombreHijo.equals(b.nombreHijo)
                        && a.dato.titulo.equals(b.dato.titulo);
            }
        });
        this.alAprobar = alAprobar;
        this.alDevolver = alDevolver;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemRevisionBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Fila<Dto.Asignacion> f = getItem(posicion);
        v.vista.titulo.setText(f.dato.titulo);
        v.vista.detalle.setText(v.vista.getRoot().getContext().getString(R.string.tarea_de, f.nombreHijo, f.dato.recompensa));
        v.vista.aprobar.setOnClickListener(x -> alAprobar.accept(f.dato));
        v.vista.devolver.setOnClickListener(x -> alDevolver.accept(f.dato));
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemRevisionBinding vista;

        Vista(ItemRevisionBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
