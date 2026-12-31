package es.upm.tfg.app.ui;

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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Momentos;
import es.upm.tfg.app.databinding.ActivityAdultoBinding;
import es.upm.tfg.app.databinding.ItemAccesoFamiliaBinding;
import es.upm.tfg.app.databinding.ItemPendienteBinding;

/**
 * Inicio del adulto (pestaña Inicio, propuesta B «panel por hijo»): arriba, una tarjeta grande por
 * hijo que se desliza de lado (monedero, su hucha, sus tareas de hoy y lo que hay que revisar; al
 * tocarla se abre su ficha) y al final la de añadir un hijo. Debajo, lo que hay para celebrar y lo que
 * espera al adulto, cada cosa con su botón (aprobar o devolver una tarea, entregar una compra, marcar
 * un pago).
 */
public class AdultoActivity extends Pantalla {

    private ActivityAdultoBinding vista;
    private AdultoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        Cambio.refrescar(this);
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
        AdaptadorPanelHijos hijos = new AdaptadorPanelHijos(this, new AdaptadorPanelHijos.Acciones() {
            @Override
            public void abrir(AdultoViewModel.ResumenHijo r) {
                abrirFicha(r);
            }

            @Override
            public void revisar(AdultoViewModel.ResumenHijo r) {
                vista.desliza.smoothScrollTo(0, vista.tituloPendientes.getTop());
            }

            @Override
            public void anadir() {
                AltaHijo.pedir(AdultoActivity.this, modelo::altaHijo);
            }
        });
        vista.pendientes.setLayoutManager(new LinearLayoutManager(this));
        vista.pendientes.setAdapter(pendientes);
        vista.hijos.setAdapter(hijos);
        // Las tarjetas se paran de una en una, como páginas.
        new PagerSnapHelper().attachToRecyclerView(vista.hijos);
        vista.hijos.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView r, int dx, int dy) {
                pintarPuntos(hijos.getItemCount());
            }
        });
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            // La primera vez, hasta que llegan los datos, no se enseñan tarjetas vacías; luego sale todo junto.
            Animar.revelar(vista.contenido, e.cargado || e.error != null);
            if (!e.cargando && e.cargado && e.error == null) {
                AlmacenTokens.SesionGuardada s = Navegacion.app(this).almacen().sesion();
                if (s != null) {
                    Precarga.adulto(getApplication(), s.familiaId + "-" + s.miembroId);
                }
            }
            pendientes.submitList(e.pendientes);
            boolean primeraVez = hijos.getItemCount() == 0;
            hijos.poner(e.hijos, e.cargado, () -> {
                if (primeraVez) {
                    vista.hijos.scrollToPosition(0); // empieza por el primer hijo, no por «Añadir hijo»
                }
                pintarPuntos(hijos.getItemCount());
            });
            boolean listo = e.cargado && e.error == null;
            vista.nadaPendiente.setVisibility(listo && e.pendientes.isEmpty() ? View.VISIBLE : View.GONE);
            if (e.cargado) {
                vista.subtitulo.setText(e.pendientes.isEmpty() ? getString(R.string.todo_al_dia)
                        : getResources().getQuantityString(R.plurals.cosas_pendientes, e.pendientes.size(), e.pendientes.size()));
            }
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            if (e.cargado && e.error == null) {
                vista.raiz.post(this::guiaSiToca);
            }
        });
        modelo.momentos().observe(this, this::pintarMomentos);
        atajo(vista.irAprende, R.drawable.ic_aprende, R.color.area_rr, R.color.area_rr_claro, R.string.atajo_videos,
                AprendeActivity.class);
        atajo(vista.irRetos, R.drawable.ic_reto, R.color.primario, R.color.primario_claro, R.string.titulo_retos,
                RetosActivity.class);
        atajo(vista.irClan, R.drawable.ic_nav_familia, R.color.area_pf, R.color.area_pf_claro, R.string.familia_clan,
                ClanActivity.class);
        atajo(vista.irDiccionario, R.drawable.ic_diccionario, R.color.area_pg, R.color.area_pg_claro,
                R.string.atajo_diccionario, GlosarioActivity.class);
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

    /** Un puntito por tarjeta; el de la que se ve, alargado y azul. */
    private void pintarPuntos(int total) {
        vista.puntos.setVisibility(total > 1 ? View.VISIBLE : View.GONE);
        LinearLayoutManager filas = (LinearLayoutManager) vista.hijos.getLayoutManager();
        int actual = filas == null ? 0 : Math.max(0, filas.findFirstCompletelyVisibleItemPosition());
        if (filas != null && filas.findFirstCompletelyVisibleItemPosition() < 0) {
            actual = Math.max(0, filas.findFirstVisibleItemPosition());
        }
        float d = getResources().getDisplayMetrics().density;
        while (vista.puntos.getChildCount() < total) {
            View p = new View(this);
            p.setBackgroundResource(R.drawable.fondo_pastilla);
            vista.puntos.addView(p);
        }
        while (vista.puntos.getChildCount() > total) {
            vista.puntos.removeViewAt(vista.puntos.getChildCount() - 1);
        }
        for (int i = 0; i < total; i++) {
            View p = vista.puntos.getChildAt(i);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    Math.round((i == actual ? 18 : 6) * d), Math.round(6 * d));
            lp.setMarginStart(Math.round(3 * d));
            lp.setMarginEnd(Math.round(3 * d));
            p.setLayoutParams(lp);
            p.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(this, i == actual ? R.color.primario : R.color.borde)));
        }
    }

    private void abrirFicha(AdultoViewModel.ResumenHijo r) {
        FichaHijoActivity.abrir(this, r.hijo);
    }

    private void pedirMotivo(Dto.Asignacion a) {
        Motivo.pedir(this, motivo -> modelo.devolver(a, motivo));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        return true;
    }

    /** El recorrido de bienvenida: la primera vez solo; desde el menú ⋮, siempre. */
    /** Un atajo cuadrado del Inicio, como los de «Para toda la familia». */
    private void atajo(ItemAccesoFamiliaBinding b, int icono, int color, int fondo, int nombre, Class<?> pantalla) {
        b.icono.setImageResource(icono);
        b.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, color)));
        b.icono.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fondo)));
        b.nombre.setText(nombre);
        b.getRoot().setContentDescription(getString(nombre));
        b.getRoot().setOnClickListener(v -> startActivity(new Intent(this, pantalla)));
    }

    @Override
    protected int presentacionGuia(boolean adulto) {
        return R.string.presentacion_adulto;
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_adulto_pendiente, R.id.pendientes, R.id.nada_pendiente),
                new Guia.Paso(R.string.guia_adulto_hijos, R.id.hijos),
                new Guia.Paso(R.string.guia_adulto_momentos, R.id.momentos),
                new Guia.Paso(R.string.guia_adulto_aprende, R.id.atajos),
                new Guia.Paso(R.string.guia_adulto_tareas, R.id.nav_tareas),
                new Guia.Paso(R.string.guia_adulto_tienda, R.id.nav_tienda),
                new Guia.Paso(R.string.guia_adulto_familia, R.id.nav_familia),
                new Guia.Paso(R.string.guia_adulto_menu, R.id.barra)};
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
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
                        Felicitar.celebrarEnvio(this);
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
