package es.upm.tfg.app.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityGlosarioBinding;
import es.upm.tfg.app.databinding.ItemPalabraBinding;
import es.upm.tfg.app.datos.Glosario.Termino;

/**
 * Diccionario del dinero: todas las palabras del glosario, en orden alfabético, con su explicación
 * para niños y un ejemplo en bellotas, y un buscador (sin tildes ni mayúsculas: «interes» encuentra
 * «interés»). No necesita el servidor, así que lo pueden abrir el hijo y el adulto en cualquier momento.
 */
public class GlosarioActivity extends AppCompatActivity {

    /** Una palabra ya con sus textos, y la versión sin tildes para buscar. */
    static final class Entrada {
        final Termino termino;
        final String palabra;
        final String texto;
        final String ejemplo;
        final String paraBuscar;

        Entrada(Termino termino, String palabra, String texto, String ejemplo) {
            this.termino = termino;
            this.palabra = Ayuda.mayuscula(palabra);
            this.texto = texto;
            this.ejemplo = ejemplo;
            this.paraBuscar = normalizar(palabra + " " + texto);
        }
    }

    private static final int[] COLORES = {R.color.area_dt, R.color.area_pg, R.color.area_rr, R.color.area_pf};

    private final List<Entrada> todas = new ArrayList<>();
    private ActivityGlosarioBinding vista;
    private Adaptador adaptador;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vista = ActivityGlosarioBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_glosario);

        // En orden alfabético, como un diccionario.
        List<Termino> orden = new ArrayList<>(Arrays.asList(Termino.values()));
        Collator abc = Collator.getInstance(new Locale("es", "ES"));
        orden.sort((a, b) -> abc.compare(getString(Ayuda.textos(a)[0]), getString(Ayuda.textos(b)[0])));
        for (Termino t : orden) {
            todas.add(new Entrada(t, getString(Ayuda.textos(t)[0]), getString(Ayuda.textos(t)[1]),
                    Ayuda.ejemplo(this, t)));
        }
        adaptador = new Adaptador();
        vista.palabras.setLayoutManager(new LinearLayoutManager(this));
        vista.palabras.setAdapter(adaptador);
        vista.buscar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filtrar(s.toString());
            }
        });
        filtrar("");
    }

    private void filtrar(String consulta) {
        List<Entrada> lista = filtrar(todas, consulta);
        adaptador.submitList(lista);
        boolean vacio = lista.isEmpty();
        vista.sinResultados.setVisibility(vacio ? View.VISIBLE : View.GONE);
        vista.sinResultados.setText(vacio ? getString(R.string.glosario_sin_resultados, consulta.trim()) : null);
    }

    /** Las entradas que contienen todas las palabras buscadas (en la palabra o en su explicación). */
    static List<Entrada> filtrar(List<Entrada> todas, String consulta) {
        String[] trozos = normalizar(consulta).trim().split("\\s+");
        List<Entrada> lista = new ArrayList<>();
        for (Entrada e : todas) {
            boolean vale = true;
            for (String t : trozos) {
                if (!t.isEmpty() && !e.paraBuscar.contains(t)) {
                    vale = false;
                    break;
                }
            }
            if (vale) {
                lista.add(e);
            }
        }
        return lista;
    }

    /** Minúsculas y sin tildes: «Interés» → «interes». */
    static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private static final class Fila extends RecyclerView.ViewHolder {
        final ItemPalabraBinding b;

        Fila(ItemPalabraBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    private static final class Adaptador extends ListAdapter<Entrada, Fila> {
        Adaptador() {
            super(new DiffUtil.ItemCallback<Entrada>() {
                @Override
                public boolean areItemsTheSame(@NonNull Entrada a, @NonNull Entrada b) {
                    return a.termino == b.termino;
                }

                @Override
                public boolean areContentsTheSame(@NonNull Entrada a, @NonNull Entrada b) {
                    return a.palabra.equals(b.palabra) && a.texto.equals(b.texto) && a.ejemplo.equals(b.ejemplo);
                }
            });
        }

        @NonNull
        @Override
        public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
            return new Fila(ItemPalabraBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Fila f, int posicion) {
            Entrada e = getItem(posicion);
            f.b.inicial.setText(e.palabra.substring(0, 1));
            // El color va con la palabra (no con su posición), para que no cambie al buscar.
            int color = COLORES[e.termino.ordinal() % COLORES.length];
            f.b.inicial.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(f.b.getRoot().getContext(), color)));
            f.b.palabra.setText(e.palabra);
            f.b.texto.setText(e.texto);
            f.b.ejemplo.setText(e.ejemplo);
        }
    }
}
