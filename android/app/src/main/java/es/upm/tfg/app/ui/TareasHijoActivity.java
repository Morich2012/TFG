package es.upm.tfg.app.ui;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Retos;
import es.upm.tfg.app.databinding.ItemRetoDestacadoBinding;
import es.upm.tfg.app.databinding.ActivityTareasHijoBinding;

/**
 * Pestaña Tareas del hijo: arriba, el reto de la semana con cómo va (o el que le han propuesto y aún
 * no ha aceptado); debajo, sus tareas de hoy con el botón para marcarlas como hechas (RF-07).
 */
public class TareasHijoActivity extends AppCompatActivity {

    private ActivityTareasHijoBinding vista;
    private HijoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTareasHijoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tareas);

        modelo = new ViewModelProvider(this).get(HijoViewModel.class);
        AdaptadorTareas adaptador = new AdaptadorTareas(modelo::marcarHecha);
        vista.tareas.setLayoutManager(new LinearLayoutManager(this));
        vista.tareas.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        View.OnClickListener abrirRetos = v -> startActivity(new Intent(this, RetosActivity.class));
        vista.irRetos.setOnClickListener(abrirRetos);
        vista.retosAnteriores.setOnClickListener(abrirRetos);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            BarraHijo.recordar(e.mecanicas, e.tieneHuchas());
            pintarReto(e);
            adaptador.submitList(e.tareas);
            int hechas = 0;
            for (Dto.Asignacion a : e.tareas) {
                if (!"PENDIENTE".equals(a.estado) && !"RECHAZADA".equals(a.estado)) {
                    hechas++;
                }
            }
            boolean hay = !e.tareas.isEmpty();
            vista.contador.setVisibility(hay ? View.VISIBLE : View.GONE);
            vista.contador.setText(getResources().getQuantityString(R.plurals.tareas_hechas, hechas, hechas,
                    e.tareas.size()));
            vista.vacio.setEtapa(e.etapa());
            vista.vacio.setVisibility(!e.cargando && e.error == null && !hay ? View.VISIBLE : View.GONE);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    /** Cuántos retos abiertos se ven en Tareas; el resto, en «Ver más retos». */
    static final int RETOS_EN_TAREAS = 2;

    /** Los retos abiertos, del de esta semana a los de las siguientes. */
    private void pintarReto(HijoViewModel.Estado e) {
        List<Dto.Reto> abiertos = new ArrayList<>();
        boolean anteriores = false;
        for (Dto.Reto r : Retos.ordenar(e.retos)) {
            if (Retos.abierto(r)) {
                abiertos.add(r);
            } else {
                anteriores = true;
            }
        }
        // Primero el de esta semana y luego los siguientes, aunque el de esta semana ya esté aceptado.
        abiertos.sort((x, y) -> String.valueOf(x.semana).compareTo(String.valueOf(y.semana)));
        vista.retos.removeAllViews();
        boolean hayRetos = abiertos.size() > 0 || anteriores;
        vista.tituloRetos.setVisibility(hayRetos ? View.VISIBLE : View.GONE);
        vista.sinRetos.setVisibility(hayRetos && abiertos.isEmpty() ? View.VISIBLE : View.GONE);
        LocalDate lunes = LocalDate.now().with(DayOfWeek.MONDAY);
        View.OnClickListener abrirRetos = v -> startActivity(new Intent(this, RetosActivity.class));
        for (Dto.Reto reto : abiertos.subList(0, Math.min(RETOS_EN_TAREAS, abiertos.size()))) {
            ItemRetoDestacadoBinding b = ItemRetoDestacadoBinding.inflate(getLayoutInflater(), vista.retos, false);
            boolean propuesto = "PROPUESTO".equals(reto.estado);
            String etiqueta = getString(propuesto ? R.string.reto_te_proponen : R.string.reto_de_la_semana);
            if (reto.semana != null && LocalDate.parse(reto.semana).isAfter(lunes)) {
                // Uno de una semana que aún no ha empezado: que se vea cuándo empieza.
                etiqueta = getString(R.string.reto_semana_que_viene, etiqueta, Textos.dia(reto.semana));
            }
            b.retoEtiqueta.setText(etiqueta);
            b.retoDescripcion.setText(reto.descripcion);
            Integer barra = TextosReto.barra(reto);
            b.retoBarra.setVisibility(barra == null || propuesto ? View.GONE : View.VISIBLE);
            b.retoBarra.setProgress(barra == null ? 0 : barra);
            String progreso = propuesto ? null : TextosReto.progreso(this, reto, false);
            b.retoProgreso.setVisibility(progreso == null ? View.GONE : View.VISIBLE);
            b.retoProgreso.setText(progreso);
            b.retoPremio.setText(getString(R.string.reto_premio_largo, Textos.monedas(this, reto.recompensa)));
            b.retoVer.setVisibility(propuesto ? View.VISIBLE : View.GONE);
            b.retoVer.setOnClickListener(abrirRetos);
            b.getRoot().setOnClickListener(abrirRetos);
            vista.retos.addView(b.getRoot());
        }
        // «Ver N retos más» solo si hay más abiertos de los que caben; si no, un enlace discreto al historial.
        int mas = abiertos.size() - RETOS_EN_TAREAS;
        vista.irRetos.setVisibility(mas > 0 ? View.VISIBLE : View.GONE);
        if (mas > 0) {
            vista.irRetos.setText(getResources().getQuantityString(R.plurals.ver_mas_retos, mas, mas));
        }
        vista.retosAnteriores.setVisibility(mas <= 0 && anteriores ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tareas);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar(); // p. ej. al volver de aceptar un reto
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        return Menus.manejar(this, item, modelo::cargar) || super.onOptionsItemSelected(item);
    }
}
