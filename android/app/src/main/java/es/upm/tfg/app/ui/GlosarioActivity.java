package es.upm.tfg.app.ui;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityGlosarioBinding;
import es.upm.tfg.app.datos.Glosario.Termino;

/**
 * Diccionario del dinero: todas las palabras del glosario con su explicación para niños y un
 * ejemplo. No necesita el servidor, así que lo pueden abrir el hijo y el adulto en cualquier momento.
 */
public class GlosarioActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        ActivityGlosarioBinding vista = ActivityGlosarioBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_glosario);

        List<Tarjeta> tarjetas = new ArrayList<>();
        tarjetas.add(Tarjeta.de("explicacion", getString(R.string.titulo_glosario))
                .detalle(getString(R.string.glosario_explicacion)).crear());
        // En orden alfabético, como un diccionario.
        List<Termino> orden = new ArrayList<>(Arrays.asList(Termino.values()));
        Collator abc = Collator.getInstance(new Locale("es", "ES"));
        orden.sort((a, b) -> abc.compare(getString(Ayuda.textos(a)[0]), getString(Ayuda.textos(b)[0])));
        for (Termino t : orden) {
            tarjetas.add(Tarjeta.de(t.name(), getString(Ayuda.textos(t)[0]))
                    .detalle(getString(Ayuda.textos(t)[1]) + "\n\n" + Ayuda.ejemplo(this, t))
                    .crear());
        }
        AdaptadorTarjetas adaptador = new AdaptadorTarjetas(false);
        vista.palabras.setLayoutManager(new LinearLayoutManager(this));
        vista.palabras.setAdapter(adaptador);
        adaptador.submitList(tarjetas);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
