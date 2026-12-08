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
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityHijoBinding;

/** Pantalla del hijo: cuánto tiene en el monedero y qué tareas tiene hoy (RF-07). */
public class HijoActivity extends AppCompatActivity {

    private ActivityHijoBinding vista;
    private HijoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityHijoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        vista.saludo.setText(getString(R.string.hola, sesion.nombre));

        modelo = new ViewModelProvider(this).get(HijoViewModel.class);
        AdaptadorTareas adaptador = new AdaptadorTareas(modelo::marcarHecha);
        vista.tareas.setLayoutManager(new LinearLayoutManager(this));
        vista.tareas.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.irTienda.setOnClickListener(v -> startActivity(new Intent(this, TiendaActivity.class)));
        vista.irHuchas.setOnClickListener(v -> startActivity(new Intent(this, HuchasActivity.class)));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.saldo.setText(e.saldo == null ? "—" : Textos.monedas(this, e.saldo));
            adaptador.submitList(e.tareas);
            vista.vacio.setVisibility(!e.cargando && e.error == null && e.tareas.isEmpty() ? View.VISIBLE : View.GONE);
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

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar(); // al volver a la app puede haber tareas aprobadas o nuevas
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
