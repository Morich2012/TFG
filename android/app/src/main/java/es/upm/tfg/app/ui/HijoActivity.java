package es.upm.tfg.app.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Novedades;
import es.upm.tfg.app.databinding.ActivityHijoBinding;

/**
 * Pantalla del hijo: cuánto tiene en el monedero, qué tareas tiene hoy (RF-07), su nivel y lo que
 * le falta por desbloquear (RF-25). Una mecánica bloqueada que se abre pronto se ve con candado y
 * su texto de desbloqueo; si está lejos o los padres la han desactivado, no se enseña.
 */
public class HijoActivity extends AppCompatActivity {

    /** Dónde se guarda la última foto del progreso, para avisar de lo nuevo (CU-26). */
    private static final String PREFERENCIAS = "progreso";

    private ActivityHijoBinding vista;
    private SharedPreferences preferencias;
    private String claveFoto;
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
        vista.irLogros.setOnClickListener(v -> startActivity(new Intent(this, LogrosActivity.class)));
        vista.irRetos.setOnClickListener(v -> startActivity(new Intent(this, RetosActivity.class)));
        vista.nivel.setOnClickListener(v -> startActivity(new Intent(this, LogrosActivity.class)));
        vista.irNumeros.setOnClickListener(v -> startActivity(new Intent(this, EstadisticasActivity.class)));
        vista.irCuestionario.setOnClickListener(v -> startActivity(new Intent(this, CuestionarioActivity.class)));
        preferencias = getSharedPreferences(PREFERENCIAS, MODE_PRIVATE);
        claveFoto = "foto-" + sesion.familiaId + "-" + sesion.miembroId;

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.saldo.setText(e.saldo == null ? "—" : Textos.monedas(this, e.saldo));
            pintarPaga(e.paga);
            pintarProgreso(e);
            celebrarNovedades(e);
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

    /** «Tu paga: 100 monedas el lunes 15/12 (30 irán a tu hucha)». */
    private void pintarPaga(Dto.ReglaPaga p) {
        boolean hay = p != null && Boolean.TRUE.equals(p.activa) && p.proximaPaga != null;
        vista.paga.setVisibility(hay ? View.VISIBLE : View.GONE);
        if (!hay) {
            return;
        }
        long ahorro = Finanzas.ahorroDePaga(p.cantidad, p.ahorro());
        String texto = getString(R.string.tu_paga, Textos.monedas(this, p.cantidad), Textos.dia(p.proximaPaga));
        if (ahorro > 0) {
            texto += " " + getString(R.string.tu_paga_ahorro, Textos.monedas(this, ahorro));
        }
        vista.paga.setText(texto);
    }

    private void pintarProgreso(HijoViewModel.Estado e) {
        Dto.Progreso p = e.progreso;
        vista.nivel.setVisibility(p == null ? View.GONE : View.VISIBLE);
        vista.barraNivel.setVisibility(p == null ? View.GONE : View.VISIBLE);
        int nivel = p == null ? 1 : p.nivel;
        int etapa = p == null || p.etapa == null ? 1 : p.etapa;
        vista.ardilla.setImageResource(Ardilla.dibujo(etapa));
        vista.ardilla.setContentDescription(p == null || p.nombreEtapa == null
                ? getString(R.string.tu_ardilla, etapa)
                : getString(R.string.tu_ardilla_nombre, etapa, p.nombreEtapa));
        if (p != null) {
            int falta = Math.max(0, p.experienciaSiguienteNivel - p.experiencia);
            vista.nivel.setText(getResources().getQuantityString(R.plurals.nivel_y_falta, falta, p.nivel, falta,
                    p.nivel + 1));
            vista.barraNivel.setProgress(p.porcentajeNivel());
        }
        // Las huchas se pueden abrir si ya tiene alguna, aunque no pueda crear más.
        boton(vista.irTienda, e, "TIENDA", false, nivel, etapa, TiendaActivity.class);
        boton(vista.irHuchas, e, "HUCHA_META", e.tieneHuchas, nivel, etapa, HuchasActivity.class);
        boton(vista.irPresupuesto, e, "PRESUPUESTO", false, nivel, etapa, PresupuestoActivity.class);
        boton(vista.irTransferir, e, "TRANSFERENCIAS", false, nivel, etapa, TransferirActivity.class);

        StringBuilder texto = new StringBuilder();
        for (Dto.MecanicaMiembro m : Desbloqueos.proximas(e.mecanicas, nivel, etapa)) {
            if (texto.length() > 0) {
                texto.append('\n');
            }
            texto.append(getString(R.string.proximo_desbloqueo, m.nombre, m.desbloqueo));
        }
        int visible = texto.length() == 0 ? View.GONE : View.VISIBLE;
        vista.tituloProximos.setVisibility(visible);
        vista.proximos.setVisibility(visible);
        vista.proximos.setText(texto);
    }

    /**
     * Si desde la última vez ha subido de nivel, se le ha abierto algo o ha conseguido un logro,
     * se lo cuenta en un diálogo con lo que enseña cada cosa nueva.
     */
    private void celebrarNovedades(HijoViewModel.Estado e) {
        if (e.progreso == null || e.mecanicas == null) {
            return;
        }
        Novedades.Foto ahora = Novedades.Foto.de(e.progreso, e.mecanicas);
        Novedades n = Novedades.entre(Novedades.Foto.leer(preferencias.getString(claveFoto, null)), ahora);
        preferencias.edit().putString(claveFoto, ahora.texto()).apply();
        if (!n.hay()) {
            return;
        }
        StringBuilder texto = new StringBuilder();
        for (String codigo : n.desbloqueadas) {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, codigo);
            if (m != null) {
                texto.append(getString(R.string.novedad_mecanica, m.nombre, m.concepto)).append('\n');
            }
        }
        for (Dto.LogroConseguido l : e.progreso.logros) {
            if (n.logros.contains(l.codigo)) {
                texto.append(getString(R.string.novedad_logro, l.nombre, l.descripcion)).append('\n');
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(n.subioDeNivel() ? getString(R.string.subes_de_nivel, n.nivel) : getString(R.string.novedades))
                .setMessage(texto.toString().trim())
                .setPositiveButton(R.string.genial, null)
                .show();
    }

    /**
     * Botón que abre una pantalla según la mecánica: normal si está desbloqueada (o si
     * {@code abrirIgualmente}), con candado si se desbloquea pronto, y oculto si no.
     */
    private void boton(MaterialButton b, HijoViewModel.Estado e, String codigo, boolean abrirIgualmente, int nivel,
            int etapa, Class<?> pantalla) {
        Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, codigo);
        if (m == null || m.desbloqueada() || abrirIgualmente) {
            b.setVisibility(View.VISIBLE);
            b.setIcon(null);
            b.setOnClickListener(v -> startActivity(new Intent(this, pantalla)));
        } else if (Desbloqueos.cercana(m, nivel, etapa)) {
            b.setVisibility(View.VISIBLE);
            b.setIconResource(R.drawable.ic_candado);
            b.setOnClickListener(v -> Toast.makeText(this, m.desbloqueo, Toast.LENGTH_LONG).show());
        } else {
            b.setVisibility(View.GONE);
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
