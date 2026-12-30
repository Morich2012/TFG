package es.upm.tfg.app.ui;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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
public class TareasHijoActivity extends Pantalla {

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
        if (estado != null) {
            verTodos = estado.getBoolean(VER_TODOS);
            verHistorial = estado.getBoolean(VER_HISTORIAL);
        }
        vista.masRetos.setOnClickListener(v -> {
            verTodos = !verTodos;
            repintarRetos();
        });
        vista.verHistorial.setOnClickListener(v -> {
            verHistorial = !verHistorial;
            repintarRetos();
            if (verHistorial) {
                vista.historial.post(() -> vista.desliza.smoothScrollTo(0, vista.historial.getTop()));
            }
        });

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            BarraHijo.recordar(e.mecanicas, e.tieneHuchas());
            BarraHijo.avisarRetos(findViewById(R.id.barra_inferior), e.retos);
            BarraHijo.avisarVideos(findViewById(R.id.barra_inferior), e);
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
        modelo.hecha().observe(this, h -> {
            Dto.Asignacion tarea = h.tomar();
            if (tarea != null) {
                LanzaBellotas.lanzar(this, tarea.recompensa, Ardilla.dibujo());
            }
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

    private static final String VER_TODOS = "ver-todos-los-retos";
    private static final String VER_HISTORIAL = "ver-historial-retos";
    /** Si se han desplegado los retos de las semanas siguientes y el historial. */
    private boolean verTodos;
    private boolean verHistorial;

    @Override
    protected void onSaveInstanceState(@NonNull Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean(VER_TODOS, verTodos);
        estado.putBoolean(VER_HISTORIAL, verHistorial);
    }

    private void repintarRetos() {
        HijoViewModel.Estado e = modelo.estado().getValue();
        if (e != null) {
            pintarReto(e);
        }
    }

    /**
     * El reto de esta semana (o el más cercano); «Ver N retos más» despliega aquí mismo los de las
     * semanas siguientes y «Historial», los pasados, con la misma tarjeta en otro tono.
     */
    private void pintarReto(HijoViewModel.Estado e) {
        List<Dto.Reto> abiertos = new ArrayList<>();
        List<Dto.Reto> pasados = new ArrayList<>();
        for (Dto.Reto r : e.retos) {
            (Retos.abierto(r) ? abiertos : pasados).add(r);
        }
        abiertos.sort((x, y) -> String.valueOf(x.semana).compareTo(String.valueOf(y.semana)));
        pasados.sort((x, y) -> String.valueOf(y.semana).compareTo(String.valueOf(x.semana)));
        boolean hayRetos = !abiertos.isEmpty() || !pasados.isEmpty();
        vista.cabeceraRetos.setVisibility(hayRetos ? View.VISIBLE : View.GONE);
        vista.sinRetos.setVisibility(hayRetos && abiertos.isEmpty() ? View.VISIBLE : View.GONE);
        LocalDate lunes = LocalDate.now().with(DayOfWeek.MONDAY);

        vista.retos.removeAllViews();
        int mostrados = verTodos ? abiertos.size() : Math.min(1, abiertos.size());
        for (Dto.Reto reto : abiertos.subList(0, mostrados)) {
            vista.retos.addView(tarjetaAbierto(reto, lunes));
        }
        int mas = abiertos.size() - 1;
        vista.cajaMasRetos.setVisibility(mas > 0 ? View.VISIBLE : View.GONE);
        String texto = verTodos ? getString(R.string.retos_ver_menos)
                : getResources().getQuantityString(R.plurals.ver_mas_retos, Math.max(mas, 1), Math.max(mas, 1));
        // Círculo naranja: cuántos de los que no se ven esperan respuesta, para que no se le pasen.
        int ocultosPorAceptar = verTodos || abiertos.size() < 2 ? 0
                : BarraHijo.porAceptar(abiertos.subList(1, abiertos.size()));
        vista.avisoMasRetos.setVisibility(ocultosPorAceptar > 0 ? View.VISIBLE : View.GONE);
        vista.avisoMasRetos.setText(String.valueOf(ocultosPorAceptar));
        vista.masRetos.setText(texto);
        vista.masRetos.setContentDescription(ocultosPorAceptar == 0 ? texto : texto + ". "
                + getResources().getQuantityString(R.plurals.retos_por_aceptar, ocultosPorAceptar, ocultosPorAceptar));

        vista.verHistorial.setVisibility(pasados.isEmpty() ? View.GONE : View.VISIBLE);
        vista.verHistorial.setText(verHistorial ? R.string.retos_historial_ocultar : R.string.retos_historial);
        vista.historial.setVisibility(verHistorial && !pasados.isEmpty() ? View.VISIBLE : View.GONE);
        vista.retosPasados.removeAllViews();
        if (verHistorial) {
            for (Dto.Reto reto : pasados) {
                vista.retosPasados.addView(tarjetaPasado(reto));
            }
        }
    }

    private View tarjetaAbierto(Dto.Reto reto, LocalDate lunes) {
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
        b.retoVer.setOnClickListener(v -> confirmarAceptar(reto));
        return b.getRoot();
    }

    /** Un reto ya cerrado: verde oscuro si lo consiguió y gris pizarra si no. */
    private View tarjetaPasado(Dto.Reto reto) {
        ItemRetoDestacadoBinding b = ItemRetoDestacadoBinding.inflate(getLayoutInflater(), vista.retosPasados, false);
        boolean superado = "SUPERADO".equals(reto.estado);
        b.getRoot().setCardBackgroundColor(ContextCompat.getColor(this,
                superado ? R.color.reto_superado : R.color.reto_pasado));
        b.retoEtiqueta.setText(getString(R.string.reto_semana, Textos.dia(reto.semana)));
        b.retoEtiqueta.setCompoundDrawablesRelativeWithIntrinsicBounds(
                superado ? R.drawable.ic_hecho : R.drawable.ic_reto, 0, 0, 0);
        TextViewCompat.setCompoundDrawableTintList(b.retoEtiqueta,
                ColorStateList.valueOf(superado ? 0xFF8FE3B0 : 0xFFCBD5E1));
        b.retoDescripcion.setText(reto.descripcion);
        b.retoDescripcion.setTextSize(17);
        b.retoBarra.setVisibility(View.GONE);
        b.retoProgreso.setText(estadoPasado(reto));
        b.retoPremio.setVisibility(superado ? View.VISIBLE : View.GONE);
        b.retoPremio.setText(getString(R.string.reto_premio_largo, Textos.monedas(this, reto.recompensa)));
        b.retoVer.setVisibility(View.GONE);
        return b.getRoot();
    }

    private String estadoPasado(Dto.Reto r) {
        switch (r.estado) {
            case "SUPERADO": return getString(R.string.reto_estado_superado, r.puntos);
            case "FALLADO": return getString(R.string.reto_estado_fallado);
            case "CADUCADO": return getString(R.string.reto_estado_caducado);
            default: return getString(R.string.reto_estado_retirado);
        }
    }

    private void confirmarAceptar(Dto.Reto r) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reto_aceptar)
                .setMessage(getString(R.string.reto_aceptar_mensaje, r.descripcion, Textos.monedas(this, r.recompensa)))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.reto_aceptar, (d, w) -> modelo.aceptarReto(r))
                .show();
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

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_th_tareas, R.id.tareas, R.id.vacio),
                new Guia.Paso(R.string.guia_th_retos, R.id.retos, R.id.sin_retos),
                new Guia.Paso(R.string.guia_th_historial, R.id.ver_historial)};
    }
}
