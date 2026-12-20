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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityAdultoBinding;
import es.upm.tfg.app.databinding.DialogoMotivoBinding;

/**
 * Inicio del adulto (pestaña Inicio): primero lo que espera por él, cada cosa con su botón
 * (aprobar o devolver una tarea, entregar una compra, marcar un pago), y debajo una tarjeta por hijo
 * que abre su ficha.
 */
public class AdultoActivity extends AppCompatActivity {

    private ActivityAdultoBinding vista;
    private AdultoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityAdultoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        setTitle(getString(R.string.hola_adulto, Navegacion.app(this).almacen().sesion().nombre));
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_inicio);

        modelo = new ViewModelProvider(this).get(AdultoViewModel.class);
        AdaptadorPendientes pendientes = new AdaptadorPendientes(new AdaptadorPendientes.Acciones() {
            @Override
            public void aprobar(Dto.Asignacion a) {
                modelo.aprobar(a);
            }

            @Override
            public void devolver(Dto.Asignacion a) {
                pedirMotivo(a);
            }

            @Override
            public void entregar(Dto.Compra c) {
                modelo.entregar(c);
            }

            @Override
            public void pagado(Dto.PagoPendiente p) {
                modelo.marcarPagado(p);
            }
        });
        AdaptadorHijos hijos = new AdaptadorHijos(this::abrirFicha);
        vista.pendientes.setLayoutManager(new LinearLayoutManager(this));
        vista.pendientes.setAdapter(pendientes);
        vista.hijos.setLayoutManager(new LinearLayoutManager(this));
        vista.hijos.setAdapter(hijos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.anadirHijo.setOnClickListener(v -> AltaHijo.pedir(this, modelo::altaHijo));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            pendientes.submitList(e.pendientes);
            hijos.submitList(e.hijos);
            boolean listo = e.cargado && e.error == null;
            vista.nadaPendiente.setVisibility(listo && e.pendientes.isEmpty() ? View.VISIBLE : View.GONE);
            vista.sinHijos.setVisibility(listo && e.hijos.isEmpty() ? View.VISIBLE : View.GONE);
            if (e.cargado) {
                vista.barra.setSubtitle(e.pendientes.isEmpty() ? getString(R.string.todo_al_dia)
                        : getResources().getQuantityString(R.plurals.cosas_pendientes, e.pendientes.size(), e.pendientes.size()));
            }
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
        modelo.cargar();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_inicio);
    }

    private void abrirFicha(AdultoViewModel.ResumenHijo r) {
        FichaHijoActivity.abrir(this, r.hijo);
    }

    /** Al devolver una tarea el servidor exige un motivo, que el hijo verá en su lista. */
    private void pedirMotivo(Dto.Asignacion a) {
        DialogoMotivoBinding dialogo = DialogoMotivoBinding.inflate(getLayoutInflater());
        MaterialAlertDialogBuilder constructor = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.motivo_titulo)
                .setView(dialogo.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.devolver, null);
        Dialogos.aceptarSiValido(constructor.show(), () -> {
            String motivo = AccesoAdultoActivity.texto(dialogo.motivo.getText());
            dialogo.motivo.setError(motivo.isEmpty() ? getString(R.string.falta_motivo) : null);
            if (motivo.isEmpty()) {
                return false;
            }
            modelo.devolver(a, motivo);
            return true;
        });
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
