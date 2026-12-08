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

/** Pantalla del adulto: revisar las tareas entregadas y ver los monederos de los hijos. */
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
        setTitle(R.string.titulo_adulto);

        modelo = new ViewModelProvider(this).get(AdultoViewModel.class);
        AdaptadorRevisiones revisiones = new AdaptadorRevisiones(modelo::aprobar, this::pedirMotivo);
        AdaptadorMonederos monederos = new AdaptadorMonederos(modelo::generarCodigo);
        vista.revisiones.setLayoutManager(new LinearLayoutManager(this));
        vista.revisiones.setAdapter(revisiones);
        vista.monederos.setLayoutManager(new LinearLayoutManager(this));
        vista.monederos.setAdapter(monederos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.irTienda.setOnClickListener(v -> startActivity(new Intent(this, TiendaAdultoActivity.class)));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            revisiones.submitList(e.porRevisar);
            monederos.submitList(e.monederos);
            vista.nadaPorRevisar.setVisibility(!e.cargando && e.error == null && e.porRevisar.isEmpty() ? View.VISIBLE : View.GONE);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        modelo.codigo().observe(this, c -> {
            if (c.tomar()) {
                mostrarCodigo(c);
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

    private void mostrarCodigo(AdultoViewModel.CodigoNuevo c) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.codigo_titulo, c.nombreHijo))
                .setMessage(c.codigo.codigo + "\n\n" + getString(R.string.codigo_mensaje, Textos.hora(c.codigo.expiraEn)))
                .setPositiveButton(R.string.aceptar, null)
                .show();
    }

    /** Al devolver una tarea el servidor exige un motivo, que el hijo verá en su lista. */
    private void pedirMotivo(Dto.Asignacion a) {
        DialogoMotivoBinding dialogo = DialogoMotivoBinding.inflate(getLayoutInflater());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.motivo_titulo)
                .setView(dialogo.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.devolver, (d, w) -> {
                    String motivo = AccesoAdultoActivity.texto(dialogo.motivo.getText());
                    if (!motivo.isEmpty()) {
                        modelo.devolver(a, motivo);
                    }
                })
                .show();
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
