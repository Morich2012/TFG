package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityAprendeBinding;

/**
 * Aprende (pestaña Yo del hijo): las lecciones de la ardilla de todo lo que ya tiene desbloqueado,
 * para repasarlas cuando quiera.
 */
public class AprendeActivity extends AppCompatActivity {

    private ActivityAprendeBinding vista;
    private AdaptadorTarjetas adaptador;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityAprendeBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_aprende);

        HijoViewModel modelo = new ViewModelProvider(this).get(HijoViewModel.class);
        adaptador = new AdaptadorTarjetas(true);
        vista.lista.setLayoutManager(new LinearLayoutManager(this));
        vista.lista.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            pintar(e.mecanicas);
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    private void pintar(List<Dto.MecanicaMiembro> mecanicas) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        tarjetas.add(Tarjeta.de("explicacion", getString(R.string.aprende_lecciones))
                .detalle(getString(R.string.aprende_explicacion)).crear());
        List<Dto.MecanicaMiembro> lista = mecanicas == null ? new ArrayList<>() : new ArrayList<>(mecanicas);
        // En el orden en que se desbloquean (el de las etapas).
        List<String> orden = new ArrayList<>(Lecciones.TEXTOS.keySet());
        lista.sort((a, b) -> Integer.compare(orden.indexOf(a.codigo), orden.indexOf(b.codigo)));
        for (Dto.MecanicaMiembro m : lista) {
            if (!m.desbloqueada() || !Lecciones.hay(m.codigo)) {
                continue;
            }
            tarjetas.add(Tarjeta.de(m.codigo, m.nombre)
                    .icono(Ardilla.dibujo())
                    .detalle(getString(R.string.aprende_concepto, m.concepto))
                    .principal(getString(R.string.aprende_repasar), () -> LeccionActivity.abrir(this,
                            Collections.singletonList(m.codigo), Collections.singletonList(m.nombre)), true)
                    .crear());
        }
        adaptador.submitList(tarjetas);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
