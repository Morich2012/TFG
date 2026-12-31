package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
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
import es.upm.tfg.app.databinding.ItemGrupoHoyBinding;
import es.upm.tfg.app.databinding.ItemTareaHoyBinding;

/**
 * Tareas de la familia para el adulto (propuesta B). «Hoy»: una tarjeta por hijo con sus tareas de
 * hoy y cuántas lleva, para aprobar o devolver lo entregado sin salir de aquí. «Todas»: la lista de
 * tareas para cambiarlas o archivarlas. El botón flotante crea una nueva (en blanco o desde plantilla).
 */
public class TareasActivity extends Pantalla {

    /** Valores del contrato (DiaSemana), en el orden en que se muestran. */
    private static final String[] DIAS = {"LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO"};
    private static final int[] NOMBRES_DIAS = {R.string.lunes, R.string.martes, R.string.miercoles, R.string.jueves,
            R.string.viernes, R.string.sabado, R.string.domingo};

    private ActivityTareasBinding vista;
    private TareasViewModel modelo;
    /** Lo último que se pintó en «Hoy». */
    private String pintadoHoy;
    /**
     * El último estado pintado de cada asignación (para todas las pantallas de Tareas del proceso):
     * el icono de una tarea que no se había visto aparece con un saltito, y el de una que ha cambiado
     * bota; al volver a la pestaña, las que ya se vieron no se mueven.
     */
    private static final java.util.Map<Long, String> PINTADO = new java.util.HashMap<>();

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
        vista.nueva.setOnClickListener(v -> elegirPlantilla(modelo.estado().getValue()));
        vista.vistas.addOnButtonCheckedListener((g, id, marcado) -> {
            if (marcado) {
                pintarVista();
            }
        });
        vista.irServicios.setOnClickListener(v -> startActivity(new Intent(this, ServiciosActivity.class)));
        vista.irPrestamos.setOnClickListener(v -> startActivity(new Intent(this, PrestamosActivity.class)));
        vista.irBote.setOnClickListener(v -> startActivity(new Intent(this, BoteActivity.class)));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            Animar.revelar(vista.contenido, e.cargado || e.error != null);
            tareas.submitList(tarjetas(e));
            pintarHoy(e);
            pintarVista();
            boolean listo = e.cargado && e.error == null;
            boolean hayHijos = !e.hijos.isEmpty();
            vista.nueva.setEnabled(hayHijos);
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

    /** Enseña «Hoy» o «Todas». */
    private void pintarVista() {
        boolean hoy = vista.vistas.getCheckedButtonId() == R.id.ver_hoy;
        vista.grupos.setVisibility(hoy ? View.VISIBLE : View.GONE);
        vista.seccionTodas.setVisibility(hoy ? View.GONE : View.VISIBLE);
    }

    /** Una tarjeta por hijo con sus tareas de hoy; las entregadas llevan sus botones de devolver y aprobar. */
    private void pintarHoy(TareasViewModel.Estado e) {
        // Si no ha cambiado nada (p. ej. al recargar al volver a la pestaña), no se rehace: al rehacer
        // las tarjetas, la barra de avance salía vacía un instante (visto en una grabación a 60 fps).
        StringBuilder firma = new StringBuilder();
        for (Dto.Miembro h : e.hijos) {
            firma.append(h.id).append(h.nombre).append(h.avatar).append(';');
        }
        for (Dto.Asignacion a : e.hoy) {
            firma.append(a.id).append(a.estado).append(a.titulo).append(a.recompensa).append(';');
        }
        if (firma.toString().equals(pintadoHoy)) {
            return;
        }
        pintadoHoy = firma.toString();
        vista.grupos.removeAllViews();
        int orden = 0;
        for (Dto.Miembro h : e.hijos) {
            ItemGrupoHoyBinding g = ItemGrupoHoyBinding.inflate(getLayoutInflater(), vista.grupos, false);
            g.avatar.setImageResource(Avatares.dibujo(h.avatar));
            g.nombre.setText(h.nombre);
            int[] cuenta = es.upm.tfg.app.datos.Resumenes.hoy(e.hoy, h.id);
            g.cuenta.setText(cuenta[1] == 0 ? getString(R.string.tareas_hoy_nada)
                    : getString(R.string.tareas_hoy_cuenta, cuenta[0], cuenta[1]));
            g.avance.setVisibility(cuenta[1] == 0 ? View.GONE : View.VISIBLE);
            g.avance.setProgressCompat(cuenta[1] == 0 ? 0 : cuenta[0] * 100 / cuenta[1], false);
            g.cabecera.setContentDescription(getString(R.string.tareas_hoy_descripcion, h.nombre, cuenta[0], cuenta[1]));
            for (Dto.Asignacion a : e.hoy) {
                if (a.hijoId != h.id) {
                    continue;
                }
                ItemTareaHoyBinding f = ItemTareaHoyBinding.inflate(getLayoutInflater(), g.filas, false);
                f.titulo.setText(a.titulo);
                f.recompensa.setText(getString(R.string.recompensa, a.recompensa));
                IconoTarea.Icono icono = IconoTarea.de(a.titulo, a.videoId != null);
                f.icono.setImageResource(icono.dibujo);
                f.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, icono.color)));
                f.icono.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, icono.fondo)));
                f.icono.setOnClickListener(Animar::menear);
                String antes = PINTADO.put(a.id, a.estado);
                if (antes == null) {
                    Animar.aparecer(f.icono, orden++);
                } else if (!antes.equals(a.estado)) {
                    Animar.botar(f.icono);
                }
                AdaptadorTareas.pintarEstado(f.estado, a.estado);
                boolean revisar = "HECHA".equals(a.estado);
                if (revisar) {
                    f.estado.setText(R.string.tareas_por_revisar); // el texto del hijo dice «Esperando a que la revisen»
                }
                f.devolver.setVisibility(revisar ? View.VISIBLE : View.GONE);
                f.aprobar.setVisibility(revisar ? View.VISIBLE : View.GONE);
                f.aprobar.setOnClickListener(v -> {
                    Animar.botar(f.icono);
                    modelo.aprobar(a);
                });
                f.devolver.setOnClickListener(v -> Motivo.pedir(this, motivo -> modelo.devolver(a, motivo)));
                g.filas.addView(f.getRoot());
            }
            vista.grupos.addView(g.getRoot());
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
                    .cifraBellotas("+" + t.recompensa)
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

    /** «Nueva tarea»: la hoja con «Haz la tuya» y las tareas ya hechas, por grupos. */
    private void elegirPlantilla(TareasViewModel.Estado e) {
        List<HojaNueva.Opcion> opciones = new ArrayList<>();
        for (Dto.PlantillaTarea p : e.plantillas) {
            IconoTarea.Icono icono = IconoTarea.de(p.titulo, false);
            opciones.add(new HojaNueva.Opcion(nombreGrupo(p.grupo), p.titulo, "+" + p.recompensaSugerida,
                    icono.dibujo, icono.color, icono.fondo, () -> pedirTarea(e, p, null),
                    () -> HojaNueva.editarPlantilla(this, p.titulo, p.recompensaSugerida, null, p.propia,
                            c -> modelo.editarPlantilla(p.id, c), () -> modelo.quitarPlantilla(p.id))));
        }
        HojaNueva.mostrar(this, R.string.nueva_tarea, R.string.nueva_tarea_propia, HojaNueva.agrupadas(opciones),
                () -> pedirTarea(e, null, null));
    }

    private String nombreGrupo(String grupo) {
        if (grupo == null) {
            return getString(R.string.grupo_otras);
        }
        return switch (grupo) {
            case "recoger" -> getString(R.string.grupo_recoger);
            case "cocina" -> getString(R.string.grupo_cocina);
            case "limpieza" -> getString(R.string.grupo_limpieza);
            case "recados" -> getString(R.string.grupo_recados);
            case "jardin" -> getString(R.string.grupo_jardin);
            case "estudio" -> getString(R.string.grupo_estudio);
            case "mascotas" -> getString(R.string.grupo_mascotas);
            case "ropa" -> getString(R.string.grupo_ropa);
            case "mias" -> getString(R.string.grupo_mias);
            default -> getString(R.string.grupo_otras);
        };
    }

    /** Alta de una tarea: qué, cuánto paga, cuándo se repite y para qué hijos. */
    /**
     * Alta de una tarea (en blanco o desde una plantilla) o cambio de una que ya existe
     * ({@code existente}): al cambiarla no se puede tocar cada cuánto se repite, y solo se envía lo
     * que cambia; lo ya asignado conserva su recompensa (lo decide el servidor).
     */
    private void pedirTarea(TareasViewModel.Estado e, Dto.PlantillaTarea plantilla, Dto.Tarea existente) {
        DialogoTareaBinding d = DialogoTareaBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoRecompensa);
        CampoEuros.titulo(d.tituloRecompensa, R.string.tarea_cuanto, R.string.tarea_cuanto_euros);
        if (plantilla != null) {
            d.titulo.setText(plantilla.titulo);
            d.recompensa.setText(String.valueOf(plantilla.recompensaSugerida));
        }
        // Solo al hacer una nueva a mano: así se añaden plantillas propias (V28).
        d.guardarPlantilla.setVisibility(existente == null && plantilla == null ? View.VISIBLE : View.GONE);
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
            if (d.guardarPlantilla.getVisibility() == View.VISIBLE && d.guardarPlantilla.isChecked()) {
                modelo.crearPlantilla(new Dto.NuevaPlantillaTarea(titulo, recompensa, null));
            }
            return true;
        });
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_ta_vistas, R.id.vistas),
                new Guia.Paso(R.string.guia_ta_nueva, R.id.nueva),
                new Guia.Paso(R.string.guia_ta_lista, R.id.tareas, R.id.sin_tareas),
                new Guia.Paso(R.string.guia_ta_mas, R.id.ir_servicios)};
    }
}
