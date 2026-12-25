package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityTareasBinding;
import es.upm.tfg.app.databinding.DialogoTareaBinding;

/** Tareas de la familia para el adulto: lista, alta (en blanco o desde plantilla), cambiar y archivar. */
public class TareasActivity extends AppCompatActivity {

    /** Valores del contrato (DiaSemana), en el orden en que se muestran. */
    private static final String[] DIAS = {"LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO"};
    private static final int[] NOMBRES_DIAS = {R.string.lunes, R.string.martes, R.string.miercoles, R.string.jueves,
            R.string.viernes, R.string.sabado, R.string.domingo};

    private ActivityTareasBinding vista;
    private TareasViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTareasBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tareas);

        modelo = new ViewModelProvider(this).get(TareasViewModel.class);
        AdaptadorTarjetas tareas = new AdaptadorTarjetas();
        vista.tareas.setLayoutManager(new LinearLayoutManager(this));
        vista.tareas.setAdapter(tareas);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.nueva.setOnClickListener(v -> pedirTarea(modelo.estado().getValue(), null, null));
        vista.desdePlantilla.setOnClickListener(v -> elegirPlantilla(modelo.estado().getValue()));
        vista.irServicios.setOnClickListener(v -> startActivity(new Intent(this, ServiciosActivity.class)));
        vista.irPrestamos.setOnClickListener(v -> startActivity(new Intent(this, PrestamosActivity.class)));
        vista.irBote.setOnClickListener(v -> startActivity(new Intent(this, BoteActivity.class)));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            tareas.submitList(tarjetas(e));
            boolean listo = !e.cargando && e.error == null;
            boolean hayHijos = !e.hijos.isEmpty();
            vista.nueva.setEnabled(hayHijos);
            vista.desdePlantilla.setEnabled(hayHijos);
            vista.sinHijos.setVisibility(listo && !hayHijos ? View.VISIBLE : View.GONE);
            vista.sinTareas.setVisibility(listo && hayHijos && e.tareas.isEmpty() ? View.VISIBLE : View.GONE);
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

    /** Al volver (p. ej., desde otra app o tras aprobar en Inicio), las tareas pueden haber cambiado. */
    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tareas);
        modelo.cargar();
    }

    private List<Tarjeta> tarjetas(TareasViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Tarea t : e.tareas) {
            List<String> nombres = new ArrayList<>();
            if (t.hijos != null) {
                for (Long id : t.hijos) {
                    nombres.add(e.nombre(id));
                }
            }
            lista.add(Tarjeta.de("t" + t.id, t.titulo)
                    .cifra("+" + t.recompensa)
                    .detalle(cuando(t) + " · " + String.join(", ", nombres))
                    .principal(getString(R.string.cambiar), () -> pedirTarea(e, null, t), true)
                    .secundaria(getString(R.string.archivar), () -> Dialogos.confirmar(this,
                            getString(R.string.archivar_tarea_titulo, t.titulo), getString(R.string.archivar_tarea_mensaje),
                            getString(R.string.archivar), () -> modelo.archivar(t)))
                    .crear());
        }
        return lista;
    }

    private String cuando(Dto.Tarea t) {
        if ("DIARIA".equals(t.periodicidad)) {
            return getString(R.string.tarea_diaria);
        }
        if ("SEMANAL".equals(t.periodicidad) && t.diasSemana != null) {
            List<String> dias = new ArrayList<>();
            for (int i = 0; i < DIAS.length; i++) {
                if (t.diasSemana.contains(DIAS[i])) {
                    dias.add(getString(NOMBRES_DIAS[i]));
                }
            }
            return String.join(", ", dias);
        }
        return getString(R.string.tarea_unica);
    }

    private void elegirPlantilla(TareasViewModel.Estado e) {
        if (e.plantillas.isEmpty()) {
            return;
        }
        String[] nombres = new String[e.plantillas.size()];
        for (int i = 0; i < nombres.length; i++) {
            Dto.PlantillaTarea p = e.plantillas.get(i);
            nombres[i] = p.titulo + " · +" + p.recompensaSugerida;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.desde_plantilla)
                .setItems(nombres, (d, i) -> pedirTarea(e, e.plantillas.get(i), null))
                .show();
    }

    /** Alta de una tarea: qué, cuánto paga, cuándo se repite y para qué hijos. */
    /**
     * Alta de una tarea (en blanco o desde una plantilla) o cambio de una que ya existe
     * ({@code existente}): al cambiarla no se puede tocar cada cuánto se repite, y solo se envía lo
     * que cambia; lo ya asignado conserva su recompensa (lo decide el servidor).
     */
    private void pedirTarea(TareasViewModel.Estado e, Dto.PlantillaTarea plantilla, Dto.Tarea existente) {
        DialogoTareaBinding d = DialogoTareaBinding.inflate(getLayoutInflater());
        if (plantilla != null) {
            d.titulo.setText(plantilla.titulo);
            d.recompensa.setText(String.valueOf(plantilla.recompensaSugerida));
        }
        List<Chip> dias = new ArrayList<>();
        for (int nombre : NOMBRES_DIAS) {
            Chip c = new Chip(this);
            c.setText(nombre);
            c.setCheckable(true);
            d.dias.addView(c);
            dias.add(c);
        }
        d.periodicidad.setOnCheckedChangeListener((g, id) ->
                d.dias.setVisibility(id == R.id.semanal ? View.VISIBLE : View.GONE));
        List<MaterialCheckBox> hijos = new ArrayList<>();
        for (Dto.Miembro h : e.hijos) {
            MaterialCheckBox c = new MaterialCheckBox(this);
            c.setText(h.nombre);
            c.setChecked(e.hijos.size() == 1);
            d.hijos.addView(c);
            hijos.add(c);
        }
        if (existente != null) {
            // El aviso va dentro de la vista: con setMessage y setView a la vez, el diálogo largo
            // dejaba los botones fuera de la pantalla (probado en el móvil).
            d.aviso.setVisibility(View.VISIBLE);
            d.titulo.setText(existente.titulo);
            d.recompensa.setText(String.valueOf(existente.recompensa));
            d.periodicidad.check("UNICA".equals(existente.periodicidad) ? R.id.unica
                    : "SEMANAL".equals(existente.periodicidad) ? R.id.semanal : R.id.diaria);
            for (int i = 0; i < d.periodicidad.getChildCount(); i++) {
                d.periodicidad.getChildAt(i).setEnabled(false);
            }
            for (int i = 0; i < DIAS.length; i++) {
                dias.get(i).setChecked(existente.diasSemana != null && existente.diasSemana.contains(DIAS[i]));
            }
            for (int i = 0; i < hijos.size(); i++) {
                hijos.get(i).setChecked(existente.hijos != null && existente.hijos.contains(e.hijos.get(i).id));
            }
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.nueva_tarea : R.string.cambiar_tarea)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(existente == null ? R.string.crear : R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String titulo = AccesoAdultoActivity.texto(d.titulo.getText());
            long recompensa = Dialogos.numero(d.recompensa.getText());
            int marcada = d.periodicidad.getCheckedRadioButtonId();
            String periodicidad = marcada == R.id.unica ? "UNICA" : marcada == R.id.semanal ? "SEMANAL" : "DIARIA";
            List<String> diasElegidos = new ArrayList<>();
            for (int i = 0; i < dias.size(); i++) {
                if (dias.get(i).isChecked()) {
                    diasElegidos.add(DIAS[i]);
                }
            }
            List<Long> elegidos = new ArrayList<>();
            for (int i = 0; i < hijos.size(); i++) {
                if (hijos.get(i).isChecked()) {
                    elegidos.add(e.hijos.get(i).id);
                }
            }
            boolean faltanDias = "SEMANAL".equals(periodicidad) && diasElegidos.isEmpty();
            d.campoTitulo.setError(titulo.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoRecompensa.setError(recompensa > 0 ? null : getString(R.string.falta_cantidad));
            d.errorDias.setVisibility(faltanDias ? View.VISIBLE : View.GONE);
            d.errorHijos.setVisibility(elegidos.isEmpty() ? View.VISIBLE : View.GONE);
            if (titulo.isEmpty() || recompensa <= 0 || faltanDias || elegidos.isEmpty()) {
                return false;
            }
            if (existente != null) {
                Dto.CambiosTarea cambios = new Dto.CambiosTarea();
                cambios.titulo = titulo.equals(existente.titulo) ? null : titulo;
                cambios.recompensa = recompensa == existente.recompensa ? null : recompensa;
                if ("SEMANAL".equals(periodicidad) && (existente.diasSemana == null
                        || !new HashSet<>(existente.diasSemana).equals(new HashSet<>(diasElegidos)))) {
                    cambios.diasSemana = diasElegidos;
                }
                if (existente.hijos == null || !new HashSet<>(existente.hijos).equals(new HashSet<>(elegidos))) {
                    cambios.hijos = elegidos;
                }
                if (!cambios.vacio()) {
                    modelo.editar(existente, cambios);
                }
                return true;
            }
            modelo.crear(new Dto.NuevaTarea(titulo, recompensa, periodicidad,
                    "SEMANAL".equals(periodicidad) ? diasElegidos : null, elegidos,
                    plantilla == null ? null : plantilla.id));
            return true;
        });
    }
}
