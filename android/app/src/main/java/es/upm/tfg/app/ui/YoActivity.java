package es.upm.tfg.app.ui;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityYoBinding;

/**
 * Pestaña Yo del hijo: su ardilla en grande (crece con él), su nivel y lo que le falta, y los accesos a
 * logros, números, presupuesto, envíos a hermanos y cuestionario. Una mecánica bloqueada que se abre
 * pronto se ve con candado y su texto de desbloqueo; si está lejos o los padres la han desactivado, no
 * se enseña (RF-25).
 */
public class YoActivity extends Pantalla {

    private ActivityYoBinding vista;
    private HijoViewModel modelo;
    private String nombre;
    private PersonalizarViewModel adornos;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        nombre = sesion.nombre;
        vista = ActivityYoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_yo);
        ArdillaViva.dar(vista.ardilla, true);

        modelo = new ViewModelProvider(this).get(HijoViewModel.class);
        vista.refrescar.setOnRefreshListener(() -> {
            modelo.cargar();
            modelo.cargarHistorial();
        });
        modelo.historial().observe(this, this::pintarFelicitaciones);
        vista.irLogros.setOnClickListener(v -> startActivity(new Intent(this, LogrosActivity.class)));
        adornos = new ViewModelProvider(this).get(PersonalizarViewModel.class);
        adornos.estado().observe(this, a -> pintarAdornos());
        vista.irPersonalizar.setOnClickListener(v -> startActivity(new Intent(this, PersonalizarActivity.class)
                .putExtra(PersonalizarActivity.ETAPA, modelo.estado().getValue().etapa())));
        vista.irNumeros.setOnClickListener(v -> startActivity(new Intent(this, EstadisticasActivity.class)));
        vista.irCuestionario.setOnClickListener(v -> startActivity(new Intent(this, CuestionarioActivity.class)));
        vista.irClan.setOnClickListener(v -> startActivity(new Intent(this, ClanActivity.class)));
        vista.irAprende.setOnClickListener(v -> startActivity(new Intent(this, AprendeActivity.class)));
        vista.irGlosario.setOnClickListener(v -> startActivity(new Intent(this, GlosarioActivity.class)));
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
            pintar(e);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        if (estado == null) {
            modelo.cargar();
            modelo.cargarHistorial();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        adornos.cargar(); // al volver de Personalizar
    }

    /** Color, marco, emblema y título elegidos en Personalizar. */
    private void pintarAdornos() {
        List<Dto.Adorno> lista = adornos.estado().getValue().adornos;
        Dto.Apariencia a = Adornos.equipada(lista);
        PersonalizarActivity.pintarCabecera(this, vista.barra, vista.cabecera, vista.marcoArdilla, vista.emblema,
                vista.tituloAdorno, a, Adornos.titulo(lista));
        vista.barraNivel.setTrackColor(Adornos.colorOscuro(this, a.color));
    }

    private void pintar(HijoViewModel.Estado e) {
        Dto.Progreso p = e.progreso;
        int nivel = e.nivel();
        int etapa = e.etapa();
        vista.ardilla.setImageResource(Ardilla.dibujo(etapa));
        vista.ardilla.setContentDescription(p == null || p.nombreEtapa == null
                ? getString(R.string.tu_ardilla, etapa)
                : getString(R.string.tu_ardilla_nombre, etapa, p.nombreEtapa));
        // Sin progreso todavía (primera carga) no se inventa «nivel 1»: solo el nombre.
        vista.titulo.setText(p == null ? nombre : getString(R.string.yo_titulo, nombre, nivel));
        vista.etapa.setVisibility(p == null ? View.INVISIBLE : View.VISIBLE);
        vista.falta.setVisibility(p == null ? View.INVISIBLE : View.VISIBLE);
        vista.barraNivel.setVisibility(p == null ? View.INVISIBLE : View.VISIBLE);
        vista.etapa.setText(p == null || p.nombreEtapa == null ? getString(R.string.yo_etapa, etapa)
                : getString(R.string.yo_etapa_nombre, etapa, p.nombreEtapa));
        if (p != null) {
            int falta = Math.max(0, p.experienciaSiguienteNivel - p.experiencia);
            vista.barraNivel.setProgress(p.porcentajeNivel());
            vista.falta.setText(getResources().getQuantityString(R.plurals.faltan_puntos_nivel, falta, falta,
                    p.nivel + 1));
        }
        int pendientes = e.videos == null ? 0 : e.videosPendientes().size();
        vista.avisoAprende.setVisibility(pendientes > 0 ? View.VISIBLE : View.GONE);
        vista.avisoAprende.setText(String.valueOf(pendientes));
        vista.irAprende.setContentDescription(pendientes == 0 ? null : getString(R.string.ir_aprende) + ". "
                + getResources().getQuantityString(R.plurals.videos_pendientes, pendientes, pendientes));
        boton(vista.irPresupuesto, R.drawable.ic_presupuesto, e, "PRESUPUESTO", PresupuestoActivity.class);
        boton(vista.irTransferir, R.drawable.ic_enviar, e, "TRANSFERENCIAS", TransferirActivity.class);
        boton(vista.irAdelanto, R.drawable.ic_adelanto, e, "ADELANTO_PAGA", AdelantoActivity.class);
        boton(vista.irServicios, R.drawable.ic_servicios, e, "SERVICIOS", ServiciosActivity.class);
        boton(vista.irPrestamos, R.drawable.ic_prestamo, e, "PRESTAMOS", PrestamosActivity.class);
        boton(vista.irBote, R.drawable.ic_bote, e, "ESTADO_FAMILIAR", BoteActivity.class);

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
        Ayuda.marcar(vista.proximos, texto);
    }

    /** Fila que abre una pantalla según la mecánica: normal si está desbloqueada, con candado si se abre pronto, y oculta si no. */
    private void boton(MaterialButton b, int icono, HijoViewModel.Estado e, String codigo, Class<?> pantalla) {
        Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, codigo);
        Dto.Video llave = m == null || m.desbloqueada() ? Llaves.llave(e.videos, codigo) : null;
        if (llave != null) {
            // Desbloqueada por nivel, pero su vídeo es la llave: primero el vídeo y su pregunta.
            String nombre = b.getText().toString();
            b.setVisibility(View.VISIBLE);
            b.setIconResource(R.drawable.ic_aprende);
            b.setIconTintResource(R.color.acento);
            b.setContentDescription(getString(R.string.llave_descripcion, nombre));
            b.setOnClickListener(v -> VideoActivity.abrirLlave(this, llave.id, pantalla, nombre));
        } else if (m == null || m.desbloqueada()) {
            b.setVisibility(View.VISIBLE);
            b.setIconResource(icono);
            b.setIconTintResource(R.color.primario);
            b.setContentDescription(null);
            b.setOnClickListener(v -> startActivity(new Intent(this, pantalla)));
        } else if (Desbloqueos.cercana(m, e.nivel(), e.etapa())) {
            b.setVisibility(View.VISIBLE);
            b.setIconResource(R.drawable.ic_candado);
            b.setIconTintResource(R.color.tinta_suave);
            b.setContentDescription(getString(R.string.bloqueado_descripcion, b.getText()));
            b.setOnClickListener(v -> Toast.makeText(this, m.desbloqueo, Toast.LENGTH_LONG).show());
        } else {
            b.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_yo);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar();
        modelo.cargarHistorial();
    }

    /** Cada felicitación, dicha por la ardilla, con quién la mandó y cuándo. */
    private void pintarFelicitaciones(List<Dto.Felicitacion> lista) {
        while (vista.felicitaciones.getChildCount() > 1) {
            vista.felicitaciones.removeViewAt(1);
        }
        vista.felicitaciones.setVisibility(lista.isEmpty() ? View.GONE : View.VISIBLE);
        for (Dto.Felicitacion f : lista) {
            Vacio v = new Vacio(this, null);
            v.setText(Textos.quienFelicita(this, f) + "\n«" + f.texto + "»\n" + getString(R.string.felicitacion_el, dia(f.creadaEn)));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            p.topMargin = getResources().getDimensionPixelSize(R.dimen.separacion_pequena);
            vista.felicitaciones.addView(v, p);
        }
    }

    private static String dia(String instante) {
        try {
            return Textos.diaLargo(OffsetDateTime.parse(instante).atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDate());
        } catch (RuntimeException e) {
            return "";
        }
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
                new Guia.Paso(R.string.guia_yo_cabecera, R.id.cabecera),
                new Guia.Paso(R.string.guia_yo_logros, R.id.ir_logros),
                new Guia.Paso(R.string.guia_yo_aprende, R.id.ir_aprende),
                new Guia.Paso(R.string.guia_yo_clan, R.id.ir_clan),
                new Guia.Paso(R.string.guia_yo_personalizar, R.id.ir_personalizar),
                new Guia.Paso(R.string.guia_yo_numeros, R.id.ir_numeros),
                new Guia.Paso(R.string.guia_yo_proximos, R.id.proximos)};
    }
}
