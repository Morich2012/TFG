package es.upm.tfg.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemTarjetaBinding;

/** Pinta una lista de {@link Tarjeta}. Sirve para todas las listas de la iteración 3. */
class AdaptadorTarjetas extends ListAdapter<Tarjeta, AdaptadorTarjetas.Vista> {

    AdaptadorTarjetas() {
        super(new DiffUtil.ItemCallback<Tarjeta>() {
            @Override
            public boolean areItemsTheSame(@NonNull Tarjeta a, @NonNull Tarjeta b) {
                return a.clave.equals(b.clave);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Tarjeta a, @NonNull Tarjeta b) {
                return a.mismoContenido(b);
            }
        });
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemTarjetaBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Tarjeta t = getItem(posicion);
        ItemTarjetaBinding b = v.vista;
        b.titulo.setText(t.titulo);
        mostrar(b.cifra, t.cifra);
        mostrar(b.detalle, t.detalle);
        b.progreso.setVisibility(t.progreso == null ? View.GONE : View.VISIBLE);
        if (t.progreso != null) {
            b.progreso.setProgress(t.progreso);
            b.progreso.setIndicatorColor(ContextCompat.getColor(b.progreso.getContext(),
                    t.colorProgreso == null ? R.color.primario : t.colorProgreso));
        }
        b.secundario.setVisibility(t.textoSecundario == null ? View.GONE : View.VISIBLE);
        b.secundario.setText(t.textoSecundario);
        b.secundario.setOnClickListener(t.secundaria == null ? null : x -> t.secundaria.run());
        b.principal.setVisibility(t.textoPrincipal == null ? View.GONE : View.VISIBLE);
        b.principal.setText(t.textoPrincipal);
        b.principal.setEnabled(t.principalActivo);
        b.principal.setOnClickListener(t.principal == null ? null : x -> t.principal.run());
        b.getRoot().setClickable(t.alPulsar != null);
        b.getRoot().setOnClickListener(t.alPulsar == null ? null : x -> t.alPulsar.run());
        b.tarro.setVisibility(t.tarro == null ? View.GONE : View.VISIBLE);
        if (t.tarro != null) {
            b.tarro.poner(t.tarro, t.tarroBloqueado);
            b.tarro.setContentDescription(t.tarroDescripcion);
            b.tarro.setClickable(t.alTocarTarro != null);
            b.tarro.setOnClickListener(t.alTocarTarro == null ? null : x -> t.alTocarTarro.run());
        }
        b.icono.setVisibility(t.icono == null ? View.GONE : View.VISIBLE);
        if (t.icono != null) {
            b.icono.setImageResource(t.icono);
            b.icono.setBackgroundResource(t.fondoIcono == null ? R.drawable.fondo_icono : t.fondoIcono);
            float dp = b.icono.getResources().getDisplayMetrics().density;
            if (t.fondoIcono == null) {
                int p = Math.round(4 * dp);
                b.icono.setPadding(p, p, p, p);
            } else {
                // Dentro del sobre: por debajo de la solapa.
                b.icono.setPadding(Math.round(15 * dp), Math.round(20 * dp), Math.round(15 * dp), Math.round(9 * dp));
            }
        }
        b.ardilla.setVisibility(t.ardilla == null ? View.GONE : View.VISIBLE);
        b.ardilla.setText(t.ardilla);
        b.botones.setVisibility(t.textoPrincipal == null && t.textoSecundario == null ? View.GONE : View.VISIBLE);
    }

    private static void mostrar(TextView vista, String texto) {
        vista.setVisibility(texto == null ? View.GONE : View.VISIBLE);
        vista.setText(texto);
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemTarjetaBinding vista;

        Vista(ItemTarjetaBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
