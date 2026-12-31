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

import java.util.function.Function;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemTarjetaBinding;

/** Pinta una lista de {@link Tarjeta}. Sirve para todas las listas de la iteración 3. */
class AdaptadorTarjetas extends ListAdapter<Tarjeta, AdaptadorTarjetas.Vista> {

    /** Si es falso, las palabras del glosario no se marcan (en el propio diccionario). */
    private final boolean marcarPalabras;

    AdaptadorTarjetas() {
        this(true);
    }

    AdaptadorTarjetas(boolean marcarPalabras) {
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
        this.marcarPalabras = marcarPalabras;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemTarjetaBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    /**
     * Ejecuta la acción de la tarjeta que hay ahora en esa fila. Si el contenido visible no cambia,
     * DiffUtil no vuelve a pintar la fila, así que la acción se busca al pulsar: si no, usaría los
     * datos de la carga anterior (p. ej., el estado vacío del principio).
     */
    private void ejecutar(Vista v, Function<Tarjeta, Runnable> accion) {
        int posicion = v.getBindingAdapterPosition();
        if (posicion == RecyclerView.NO_POSITION) {
            return;
        }
        Runnable r = accion.apply(getItem(posicion));
        if (r != null) {
            r.run();
        }
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Tarjeta t = getItem(posicion);
        ItemTarjetaBinding b = v.vista;
        b.titulo.setText(t.titulo);
        mostrar(b.cifra, t.cifra);
        LogoBellota.alLado(b.cifra, t.cifraBellotas);
        if (t.cifraXp) {
            PuntosNivel.alLado(b.cifra, true);
        }
        mostrar(b.detalle, t.detalle);
        if (marcarPalabras && t.detalle != null) {
            Ayuda.marcar(b.detalle, t.detalle);
        }
        b.progreso.setVisibility(t.progreso == null ? View.GONE : View.VISIBLE);
        if (t.progreso != null) {
            b.progreso.setProgress(t.progreso);
            b.progreso.setIndicatorColor(ContextCompat.getColor(b.progreso.getContext(),
                    t.colorProgreso == null ? R.color.primario : t.colorProgreso));
        }
        b.secundario.setVisibility(t.textoSecundario == null ? View.GONE : View.VISIBLE);
        b.secundario.setText(t.textoSecundario);
        b.secundario.setOnClickListener(t.secundaria == null ? null : x -> ejecutar(v, c -> c.secundaria));
        b.principal.setVisibility(t.textoPrincipal == null ? View.GONE : View.VISIBLE);
        b.principal.setText(t.textoPrincipal);
        LogoBellota.enBoton(b.principal, t.botonesBellota);
        LogoBellota.enBoton(b.secundario, t.botonesBellota);
        b.principal.setEnabled(t.principalActivo);
        b.principal.setOnClickListener(t.principal == null ? null : x -> ejecutar(v, c -> c.principal));
        b.getRoot().setClickable(t.alPulsar != null);
        b.flecha.setVisibility(t.alPulsar != null && t.tarro == null ? View.VISIBLE : View.GONE);
        b.getRoot().setOnClickListener(t.alPulsar == null ? null : x -> ejecutar(v, c -> c.alPulsar));
        b.tarro.setVisibility(t.tarro == null ? View.GONE : View.VISIBLE);
        if (t.tarro != null) {
            b.tarro.estilo(t.tarroEstilo);
            b.tarro.poner(t.tarro, t.tarroBloqueado);
            b.tarro.setContentDescription(t.tarroDescripcion);
            // Al tocarlo, las bellotas botan; si además abre algo (el simulador), espera a verlo.
            b.tarro.setClickable(true);
            b.tarro.setOnClickListener(x -> {
                b.tarro.agitar();
                if (t.alTocarTarro != null) {
                    x.postDelayed(() -> ejecutar(v, c -> c.alTocarTarro), android.animation.ValueAnimator.areAnimatorsEnabled() ? 450 : 0);
                }
            });
        }
        b.icono.setVisibility(t.icono == null ? View.GONE : View.VISIBLE);
        if (t.icono != null) {
            b.icono.setImageResource(t.icono);
            b.icono.setImageTintList(t.tinteIcono == null ? null
                    : android.content.res.ColorStateList.valueOf(ContextCompat.getColor(b.icono.getContext(), t.tinteIcono)));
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
        if (marcarPalabras && t.ardilla != null) {
            Ayuda.marcar(b.ardilla, t.ardilla);
        } else {
            b.ardilla.setText(t.ardilla);
        }
        b.extra.setVisibility(t.textoExtra == null ? View.GONE : View.VISIBLE);
        b.extra.setText(t.textoExtra);
        if (t.iconoExtra != null) {
            b.extra.setIconResource(t.iconoExtra);
        }
        b.extra.setOnClickListener(t.extra == null ? null : x -> ejecutar(v, c -> c.extra));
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
