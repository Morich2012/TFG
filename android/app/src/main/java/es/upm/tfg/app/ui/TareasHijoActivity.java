package es.upm.tfg.app.ui;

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
        vista.tarjetaReto.setOnClickListener(abrirRetos);
        vista.retoVer.setOnClickListener(abrirRetos);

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

    /** El primer reto abierto (los propuestos, que esperan respuesta, antes que los aceptados). */
    private void pintarReto(HijoViewModel.Estado e) {
        Dto.Reto reto = null;
        for (Dto.Reto r : Retos.ordenar(e.retos)) {
            if (Retos.abierto(r)) {
                reto = r;
                break;
            }
        }
        vista.tarjetaReto.setVisibility(reto == null ? View.GONE : View.VISIBLE);
        if (reto == null) {
            return;
        }
        boolean propuesto = "PROPUESTO".equals(reto.estado);
        vista.retoEtiqueta.setText(propuesto ? R.string.reto_te_proponen : R.string.reto_de_la_semana);
        vista.retoDescripcion.setText(reto.descripcion);
        Integer barra = TextosReto.barra(reto);
        vista.retoBarra.setVisibility(barra == null || propuesto ? View.GONE : View.VISIBLE);
        vista.retoBarra.setProgress(barra == null ? 0 : barra);
        String progreso = propuesto ? null : TextosReto.progreso(this, reto, false);
        vista.retoProgreso.setVisibility(progreso == null ? View.GONE : View.VISIBLE);
        vista.retoProgreso.setText(progreso);
        vista.retoPremio.setText(getString(R.string.reto_premio_largo, Textos.monedas(this, reto.recompensa)));
        vista.retoVer.setVisibility(propuesto ? View.VISIBLE : View.GONE);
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
