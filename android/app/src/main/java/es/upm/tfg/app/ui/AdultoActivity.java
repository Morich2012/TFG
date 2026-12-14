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
import es.upm.tfg.app.databinding.DialogoHijoBinding;
import es.upm.tfg.app.databinding.DialogoMotivoBinding;

/** Pantalla del adulto: revisar las tareas entregadas y ver los monederos de los hijos. */
public class AdultoActivity extends AppCompatActivity {

    /** Los mismos límites que valida el servidor (AltaHijoPeticion). */
    private static final int ANIO_MINIMO = 2005;
    private static final int ANIO_MAXIMO = 2022;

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
        AdaptadorMonederos monederos = new AdaptadorMonederos(modelo::generarCodigo, this::abrirFicha);
        vista.revisiones.setLayoutManager(new LinearLayoutManager(this));
        vista.revisiones.setAdapter(revisiones);
        vista.monederos.setLayoutManager(new LinearLayoutManager(this));
        vista.monederos.setAdapter(monederos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.irTienda.setOnClickListener(v -> startActivity(new Intent(this, TiendaAdultoActivity.class)));
        vista.irTareas.setOnClickListener(v -> startActivity(new Intent(this, TareasActivity.class)));
        vista.irRetos.setOnClickListener(v -> startActivity(new Intent(this, RetosActivity.class)));
        vista.irCuestionario.setOnClickListener(v -> startActivity(new Intent(this, CuestionarioActivity.class)));
        vista.anadirHijo.setOnClickListener(v -> pedirHijo());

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

    private void abrirFicha(AdultoViewModel.Fila<Dto.Cuenta> hijo) {
        startActivity(new Intent(this, FichaHijoActivity.class)
                .putExtra(FichaHijoActivity.EXTRA_HIJO, (long) hijo.dato.titularId)
                .putExtra(FichaHijoActivity.EXTRA_NOMBRE, hijo.nombreHijo));
    }

    private void mostrarCodigo(AdultoViewModel.CodigoNuevo c) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.codigo_titulo, c.nombreHijo))
                .setMessage(c.codigo.codigo + "\n\n" + getString(R.string.codigo_mensaje, Textos.hora(c.codigo.expiraEn)))
                .setPositiveButton(R.string.aceptar, null)
                .show();
    }

    /**
     * Alta de un hijo: nombre, año de nacimiento (opcional; no se guarda la fecha completa) y el
     * consentimiento del adulto para tratar los datos del menor, que el servidor exige.
     */
    private void pedirHijo() {
        DialogoHijoBinding d = DialogoHijoBinding.inflate(getLayoutInflater());
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.anadir_hijo)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.anadir, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            String textoAnio = AccesoAdultoActivity.texto(d.anio.getText());
            Integer anio = textoAnio.isEmpty() ? null : (int) Dialogos.numero(textoAnio);
            boolean anioValido = anio == null || (anio >= ANIO_MINIMO && anio <= ANIO_MAXIMO);
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoAnio.setError(anioValido ? null : getString(R.string.anio_nacimiento_ayuda));
            d.consentimiento.setError(d.consentimiento.isChecked() ? null : getString(R.string.falta_consentimiento));
            if (nombre.isEmpty() || !anioValido || !d.consentimiento.isChecked()) {
                return false;
            }
            modelo.altaHijo(nombre, anio);
            return true;
        });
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
