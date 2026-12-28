package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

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
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Momentos;
import es.upm.tfg.app.databinding.ActivityAdultoBinding;
import es.upm.tfg.app.databinding.DialogoMotivoBinding;
import es.upm.tfg.app.databinding.ItemPendienteBinding;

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
        PermisoAvisos.pedirSiFalta(this);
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

            @Override
            public void prestamo(Dto.Prestamo l, boolean aprobado) {
                modelo.resolverPrestamo(l, aprobado);
            }

            @Override
            public void pagarServicio(Dto.Contrato c) {
                modelo.pagarServicio(c);
            }

            @Override
            public void adelanto(Dto.Adelanto a, boolean aprobado) {
                modelo.resolverAdelanto(a, aprobado);
            }

            @Override
            public void donacionEntregada(Dto.Donacion d, Dto.Miembro hijo) {
                // «La familia duplica»: por defecto se propone poner lo mismo que el hijo.
                new MaterialAlertDialogBuilder(AdultoActivity.this)
                        .setTitle(R.string.entregar_donacion_titulo)
                        .setMessage(getString(R.string.entregar_donacion_mensaje, hijo.nombre,
                                Finanzas.euros(d.importeCentimos), d.causa, Finanzas.euros(2 * d.importeCentimos)))
                        .setPositiveButton(R.string.poner_lo_mismo, (x, w) -> modelo.entregarDonacion(d, true))
                        .setNeutralButton(R.string.solo_lo_suyo, (x, w) -> modelo.entregarDonacion(d, false))
                        .setNegativeButton(R.string.cancelar, null)
                        .show();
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
            if (e.cargado && e.error == null) {
                vista.raiz.post(() -> guia(false));
            }
        });
        modelo.momentos().observe(this, this::pintarMomentos);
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
        menu.findItem(R.id.ver_guia).setVisible(true);
        return true;
    }

    /** Guía de bienvenida: la primera vez sola; desde el menú, siempre. */
    private void guia(boolean otraVez) {
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            return;
        }
        String clave = "adulto-" + sesion.familiaId + "-" + sesion.miembroId;
        Guia.Paso[] pasos = {
                new Guia.Paso(R.string.guia_adulto_pendiente, R.id.pendientes, R.id.nada_pendiente),
                new Guia.Paso(R.string.guia_adulto_hijos, R.id.anadir_hijo),
                new Guia.Paso(R.string.guia_adulto_tareas, R.id.nav_tareas),
                new Guia.Paso(R.string.guia_adulto_tienda, R.id.nav_tienda),
                new Guia.Paso(R.string.guia_adulto_familia, R.id.nav_familia)};
        if (otraVez) {
            Guia.mostrar(this, clave, R.drawable.ardilla_1, pasos);
        } else {
            Guia.mostrarSiToca(this, clave, R.drawable.ardilla_1, pasos);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.ver_guia) {
            guia(true);
            return true;
        }
        return Menus.manejar(this, item, modelo::cargar) || super.onOptionsItemSelected(item);
    }

    /** Una tarjeta por hijo con lo que ha conseguido, para que los padres le feliciten en persona. */
    private void pintarMomentos(List<AdultoViewModel.MomentosHijo> lista) {
        // El primer hijo es el título de la sección; las tarjetas van detrás.
        while (vista.momentos.getChildCount() > 1) {
            vista.momentos.removeViewAt(1);
        }
        vista.momentos.setVisibility(lista.isEmpty() ? View.GONE : View.VISIBLE);
        for (AdultoViewModel.MomentosHijo m : lista) {
            ItemPendienteBinding b = ItemPendienteBinding.inflate(getLayoutInflater(), vista.momentos, false);
            b.avatar.setImageResource(Avatares.dibujo(m.hijo.avatar));
            b.titulo.setText(getString(R.string.momento_titulo, m.hijo.nombre));
            List<String> lineas = new ArrayList<>();
            for (Momentos.Momento x : m.momentos) {
                lineas.add(texto(x));
            }
            b.detalle.setText(String.join("\n", lineas));
            b.principal.setText(R.string.momento_visto);
            b.principal.setContentDescription(getString(R.string.momento_visto_descripcion, m.hijo.nombre));
            b.principal.setOnClickListener(v -> modelo.visto(m));
            b.secundaria.setVisibility(View.VISIBLE);
            b.secundaria.setText(R.string.felicitale);
            b.secundaria.setContentDescription(getString(R.string.felicitale_a, m.hijo.nombre));
            b.secundaria.setOnClickListener(v -> Felicitar.pedir(this, m.hijo.nombre,
                    texto -> modelo.felicitar(m.hijo.id, texto, motivo(m.momentos), () -> {
                        Toast.makeText(this, getString(R.string.felicitacion_enviada, m.hijo.nombre),
                                Toast.LENGTH_SHORT).show();
                        modelo.visto(m);
                    })));
            vista.momentos.addView(b.getRoot());
        }
    }

    /**
     * Por qué se le felicita, dicho al hijo: «Has llenado tu hucha «Bici» y has superado tu reto de
     * la semana». Se guarda con la felicitación para que lo vea junto al mensaje (140 caracteres como mucho).
     */
    private String motivo(List<Momentos.Momento> momentos) {
        StringBuilder s = new StringBuilder();
        for (Momentos.Momento m : momentos) {
            String frase;
            switch (m.tipo) {
                case HUCHA_LLENA:
                    frase = m.nombre.isEmpty() ? getString(R.string.motivo_hucha_sin_nombre)
                            : getString(R.string.motivo_hucha, m.nombre);
                    break;
                case RETO_SUPERADO:
                    frase = getString(R.string.motivo_reto);
                    break;
                default:
                    frase = getString(R.string.motivo_logro, m.nombre);
            }
            String siguiente = s.length() == 0 ? frase
                    : s + getString(R.string.motivo_y) + Character.toLowerCase(frase.charAt(0)) + frase.substring(1);
            if (siguiente.length() > 140) {
                break;
            }
            s.setLength(0);
            s.append(siguiente);
        }
        return s.length() == 0 ? null : s.toString();
    }

    private String texto(Momentos.Momento m) {
        switch (m.tipo) {
            case HUCHA_LLENA:
                return m.nombre.isEmpty() ? getString(R.string.momento_hucha_sin_nombre)
                        : getString(R.string.momento_hucha, m.nombre);
            case RETO_SUPERADO:
                return getString(R.string.momento_reto);
            default:
                return getString(R.string.momento_logro, m.nombre);
        }
    }
}
