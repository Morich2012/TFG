package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Consejos;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Momentos;
import es.upm.tfg.app.datos.Novedades;
import es.upm.tfg.app.databinding.ActivityHijoBinding;

/**
 * Inicio del hijo (pestaña Inicio): primero sus tareas de hoy (RF-07); arriba, en pequeño, su ardilla,
 * su nivel y su saldo; debajo, su próxima paga, la hucha que tiene más cerca de la meta y un consejo
 * de la ardilla. Lo demás está en las otras pestañas de la barra inferior.
 */
public class HijoActivity extends AppCompatActivity {

    private ActivityHijoBinding vista;
    private SharedPreferences preferencias;
    /** Dónde se guarda la última foto del progreso, para avisar de lo nuevo (CU-26). */
    private String claveFoto;
    private long familiaId;
    /** Familia y miembro, para recordar qué lecciones ha visto. */
    private String claveMiembro;
    private HijoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        PermisoAvisos.pedirSiFalta(this);
        vista = ActivityHijoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        setTitle(getString(R.string.hola, sesion.nombre));
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_inicio);

        modelo = new ViewModelProvider(this).get(HijoViewModel.class);
        AdaptadorTareas adaptador = new AdaptadorTareas(modelo::marcarHecha);
        vista.tareas.setLayoutManager(new LinearLayoutManager(this));
        vista.tareas.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.ardilla.setOnClickListener(v -> BarraHijo.abrir(this, R.id.nav_yo));
        vista.zonaNivel.setOnClickListener(v -> startActivity(new Intent(this, LogrosActivity.class)));
        vista.tarjetaHucha.setOnClickListener(v -> BarraHijo.abrir(this, R.id.nav_huchas));
        preferencias = getSharedPreferences(Celebracion.PREFERENCIAS, MODE_PRIVATE);
        claveFoto = Celebracion.claveFoto(sesion.familiaId, sesion.miembroId);
        familiaId = sesion.familiaId;
        claveMiembro = sesion.familiaId + "-" + sesion.miembroId;

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.saldo.setText(e.saldo == null ? "—" : Textos.numero(e.saldo));
            vista.saldo.setContentDescription(e.saldo == null ? null
                    : getString(R.string.saldo_descripcion, Textos.monedas(this, e.saldo)));
            pintarArbol(e.saldo);
            pintarPaga(e.paga);
            pintarProgreso(e);
            pintarTareas(e);
            adaptador.submitList(e.tareas);
            Dto.Cuenta hucha = pintarHucha(e);
            pintarConsejo(e, hucha);
            celebrarNovedades(e);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            if (!e.cargando && e.error == null && e.progreso != null
                    && !celebrando) {
                vista.raiz.post(() -> guia(false));
            }
        });
        modelo.felicitaciones().observe(this, this::pintarFelicitacion);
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Vuelve desde otra pestaña: marca Inicio y recarga por si algo ha cambiado.
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_inicio);
        modelo.cargar();
    }

    /**
     * El árbol del monedero. Si ha pasado a una etapa nueva desde la última vez que lo vio, el
     * árbol da un saltito y la ardilla lo dice (solo cuando crece: si gasta, cambia sin más).
     */
    private void pintarArbol(Long saldo) {
        vista.tarjetaArbol.setVisibility(saldo == null ? View.GONE : View.VISIBLE);
        if (saldo == null) {
            return;
        }
        int etapa = Arbol.etapa(saldo);
        String nombre = getResources().getStringArray(R.array.arbol_nombres)[etapa - 1];
        long falta = Arbol.falta(saldo);
        String detalle = falta == 0 ? getString(R.string.arbol_maximo)
                : getString(R.string.arbol_falta, Textos.faltan(this, falta));
        vista.arbol.setImageResource(Arbol.dibujo(etapa));
        vista.arbolSaldo.setText(Textos.monedas(this, saldo));
        vista.arbolNombre.setText(getString(R.string.arbol_etapa, etapa, nombre));
        vista.arbolFalta.setText(detalle);
        vista.tarjetaArbol.setContentDescription(getString(R.string.arbol_descripcion, Textos.monedas(this, saldo), detalle));

        String clave = "arbol-" + claveMiembro;
        int antes = preferencias.getInt(clave, 0);
        preferencias.edit().putInt(clave, etapa).apply();
        if (antes > 0 && etapa > antes) {
            vista.arbolFalta.setText(getString(R.string.arbol_crecio));
            vista.tarjetaArbol.announceForAccessibility(getString(R.string.arbol_crecio));
            if (ValueAnimator.areAnimatorsEnabled()) {
                vista.arbol.setScaleX(0.6f);
                vista.arbol.setScaleY(0.6f);
                vista.arbol.animate().scaleX(1f).scaleY(1f).setDuration(700)
                        .setInterpolator(new OvershootInterpolator(2.5f)).start();
            }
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
        Ayuda.marcar(vista.paga, texto);
    }

    private void pintarProgreso(HijoViewModel.Estado e) {
        Dto.Progreso p = e.progreso;
        BarraHijo.recordar(e.mecanicas, e.tieneHuchas());
        int etapa = e.etapa();
        vista.ardilla.setImageResource(Ardilla.dibujo(etapa));
        vista.ardillaConsejo.setImageResource(Ardilla.dibujo(etapa));
        vista.vacio.setEtapa(etapa);
        Ardilla.recordar(etapa);
        vista.ardilla.setContentDescription(p == null || p.nombreEtapa == null
                ? getString(R.string.tu_ardilla, etapa)
                : getString(R.string.tu_ardilla_nombre, etapa, p.nombreEtapa));
        vista.zonaNivel.setVisibility(p == null ? View.INVISIBLE : View.VISIBLE);
        if (p != null) {
            int falta = Math.max(0, p.experienciaSiguienteNivel - p.experiencia);
            vista.nivel.setText(getString(R.string.nivel_n, p.nivel));
            vista.barraNivel.setProgress(p.porcentajeNivel());
            vista.faltaNivel.setText(getResources().getQuantityString(R.plurals.faltan_puntos, falta, falta));
            vista.zonaNivel.setContentDescription(getResources().getQuantityString(R.plurals.nivel_y_falta, falta,
                    p.nivel, falta, p.nivel + 1));
        }
    }

    private void pintarTareas(HijoViewModel.Estado e) {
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
        vista.vacio.setVisibility(!e.cargando && e.error == null && !hay ? View.VISIBLE : View.GONE);
    }

    /** La hucha que tiene más cerca de su meta; null si no tiene ninguna con meta pendiente. */
    private Dto.Cuenta pintarHucha(HijoViewModel.Estado e) {
        Dto.Cuenta h = Consejos.huchaMasCercana(e.huchas);
        vista.tarjetaHucha.setVisibility(h == null ? View.GONE : View.VISIBLE);
        if (h != null) {
            vista.huchaNombre.setText(h.nombre);
            vista.huchaProgreso.setProgress(Consejos.porcentaje(h));
            vista.huchaFalta.setText(getString(R.string.te_faltan, Textos.faltan(this, Consejos.falta(h))));
        }
        return h;
    }

    /**
     * Si parte de su paga va sola a la hucha que tiene más cerca de la meta, la ardilla le dice en
     * cuántas semanas la llenará a ese ritmo; si no, le anima con esa hucha o le da un consejo general
     * distinto cada día.
     */
    private void pintarConsejo(HijoViewModel.Estado e, Dto.Cuenta hucha) {
        long porSemana = hucha == null ? 0 : ahorroSemanal(e.paga, hucha);
        String texto;
        if (hucha != null && porSemana > 0) {
            long semanas = Consejos.semanasHasta(Consejos.falta(hucha), porSemana);
            texto = getResources().getQuantityString(R.plurals.consejo_hucha, (int) Math.min(semanas, 1000),
                    Textos.monedas(this, porSemana), hucha.nombre, semanas);
        } else if (hucha != null) {
            texto = getString(R.string.consejo_hucha_sin_paga, Textos.faltan(this, Consejos.falta(hucha)), hucha.nombre);
        } else {
            String[] consejos = getResources().getStringArray(R.array.consejos);
            texto = consejos[Consejos.delDia(LocalDate.now(), consejos.length)];
        }
        vista.consejo.setText(texto);
    }

    /** Lo que su paga mete cada semana en esa hucha (la mensual, repartida en 4 semanas por abajo). */
    private static long ahorroSemanal(Dto.ReglaPaga p, Dto.Cuenta hucha) {
        if (p == null || !Boolean.TRUE.equals(p.activa) || p.huchaDestinoId == null || p.huchaDestinoId != hucha.id) {
            return 0;
        }
        long ahorro = Finanzas.ahorroDePaga(p.cantidad, p.ahorro());
        return "MENSUAL".equals(p.periodicidad) ? ahorro / 4 : ahorro;
    }

    /** La última felicitación que se ha recibido con confeti, para no lanzarlo cada vez que se recarga. */
    private long felicitacionCelebrada = -1;

    /** La felicitación sin leer más reciente, dicha por la ardilla; al tocarla se lee y sale la siguiente. */
    private void pintarFelicitacion(List<Dto.Felicitacion> lista) {
        if (lista.isEmpty()) {
            vista.felicitacion.setVisibility(View.GONE);
            return;
        }
        Dto.Felicitacion f = lista.get(0);
        vista.felicitacion.setText(getString(R.string.te_dice, f.autorNombre) + "\n«" + f.texto + "»\n"
                + getString(R.string.felicitacion_toca));
        vista.felicitacion.setVisibility(View.VISIBLE);
        vista.felicitacion.setOnClickListener(v -> modelo.leer(f));
        if (f.id != felicitacionCelebrada && !celebrando) {
            felicitacionCelebrada = f.id;
            Confeti.lanzar(this);
        }
    }

    /** true mientras hay celebraciones por enseñar: la guía espera a que terminen. */
    private boolean celebrando;
    /** Mecánicas desbloqueadas en la última celebración, para su lección. */
    private List<String> leccionesPendientes = new ArrayList<>();

    /**
     * Celebra lo que ha pasado desde la última vez, de forma gradual: a pantalla completa los momentos
     * grandes (cada hucha llena y la nueva etapa) y, después, con confeti pequeño y un diálogo, el
     * nivel, los retos superados, los logros y lo que se ha desbloqueado.
     */
    private void celebrarNovedades(HijoViewModel.Estado e) {
        if (e.progreso == null || e.mecanicas == null || e.cargando || celebrando) {
            return;
        }
        Novedades.Foto ahora = Novedades.Foto.de(e.progreso, e.mecanicas, e.huchas, e.retos);
        Novedades n = Novedades.entre(Novedades.Foto.leer(preferencias.getString(claveFoto, null)), ahora);
        preferencias.edit().putString(claveFoto, ahora.texto()).apply();
        if (!n.hay()) {
            return;
        }
        celebrando = true;
        leccionesPendientes = new ArrayList<>(n.desbloqueadas);
        ArrayDeque<Consumer<Runnable>> cola = new ArrayDeque<>();
        // Los puntos se cuentan una sola vez, en la primera pantalla.
        int[] puntos = {n.puntos};
        for (Dto.Cuenta h : e.huchas) {
            if (n.huchasLlenas.contains(String.valueOf(h.id))) {
                cola.add(siguiente -> huchaLlena(e, h, puntos, siguiente));
            }
        }
        if (n.cambioDeEtapa()) {
            cola.add(siguiente -> nuevaEtapa(e, n, puntos, siguiente));
        }
        String resto = novedadesPequenas(e, n, !n.cambioDeEtapa());
        if (n.subioDeNivel() || !resto.isEmpty()) {
            cola.add(siguiente -> {
                Confeti.lanzar(this);
                androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(this)
                        .setOnDismissListener(x -> siguiente.run())
                        .setTitle(n.subioDeNivel() ? getString(R.string.subes_de_nivel, n.nivel)
                                : getString(R.string.novedades))
                        .setMessage(resto)
                        .setPositiveButton(R.string.genial, null)
                        .show();
                if (d.getWindow() != null) {
                    d.getWindow().setDimAmount(0.2f); // el confeti cae detrás y se ve con su color
                }
            });
        }
        seguir(cola);
    }

    /** Enseña la siguiente celebración de la cola; al acabar, la guía si toca. */
    private void seguir(ArrayDeque<Consumer<Runnable>> cola) {
        Consumer<Runnable> paso = cola.poll();
        if (paso == null || isFinishing()) {
            celebrando = false;
            if (!abrirLecciones()) {
                guia(false);
            }
            return;
        }
        paso.accept(() -> seguir(cola));
    }

    /**
     * Después de celebrarlo, la ardilla explica cada mecánica recién desbloqueada antes de usarla.
     * Devuelve true si ha abierto alguna lección.
     */
    private boolean abrirLecciones() {
        HijoViewModel.Estado e = modelo.estado().getValue();
        if (leccionesPendientes.isEmpty() || e == null) {
            return false;
        }
        List<String> codigos = Lecciones.pendientes(this, claveMiembro, leccionesPendientes);
        leccionesPendientes = new ArrayList<>();
        List<String> nombres = new ArrayList<>();
        for (String c : codigos) {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, c);
            nombres.add(m == null ? c : m.nombre);
        }
        if (codigos.isEmpty()) {
            return false;
        }
        LeccionActivity.abrir(this, codigos, nombres);
        return true;
    }

    private void huchaLlena(HijoViewModel.Estado e, Dto.Cuenta h, int[] puntos, Runnable siguiente) {
        Celebracion.huchaLlena(this, familiaId, h, Ardilla.dibujo(e.etapa()), puntos[0], siguiente);
        puntos[0] = 0;
    }

    private void nuevaEtapa(HijoViewModel.Estado e, Novedades n, int[] puntos, Runnable siguiente) {
        Celebracion.Datos d = new Celebracion.Datos();
        d.ardilla = Ardilla.dibujo(n.etapa);
        d.titulo = getString(R.string.etapa_titulo);
        d.subtitulo = e.progreso.nombreEtapa == null ? null
                : getString(R.string.etapa_subtitulo, e.progreso.nombreEtapa);
        d.leccion = getString(R.string.etapa_leccion);
        List<String> nombres = new ArrayList<>();
        for (String codigo : n.desbloqueadas) {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, codigo);
            if (m != null) {
                nombres.add(m.nombre);
            }
        }
        d.desbloqueos = nombres.isEmpty() ? null : getString(R.string.etapa_desbloqueos, String.join(", ", nombres));
        d.puntos = puntos[0];
        puntos[0] = 0;
        Celebracion.mostrar(this, d, siguiente);
    }

    /** Texto del diálogo pequeño: retos, logros y, si no hubo pantalla de etapa, lo desbloqueado. */
    private String novedadesPequenas(HijoViewModel.Estado e, Novedades n, boolean conMecanicas) {
        StringBuilder texto = new StringBuilder();
        if (conMecanicas) {
            for (String codigo : n.desbloqueadas) {
                Dto.MecanicaMiembro m = Desbloqueos.buscar(e.mecanicas, codigo);
                if (m != null) {
                    // Si el concepto solo repite el nombre («Interés compuesto»), basta con el nombre.
                    boolean repite = m.concepto == null
                            || m.nombre.toLowerCase(Locale.ROOT).contains(m.concepto.toLowerCase(Locale.ROOT));
                    texto.append(repite ? getString(R.string.novedad_mecanica_sola, m.nombre)
                            : getString(R.string.novedad_mecanica, m.nombre, m.concepto)).append('\n');
                }
            }
        }
        for (Dto.Reto r : e.retos) {
            if (n.retosSuperados.contains(String.valueOf(r.id))) {
                texto.append(getString(R.string.novedad_reto, r.descripcion)).append('\n');
            }
        }
        for (Dto.LogroConseguido l : e.progreso.logros) {
            if (n.logros.contains(l.codigo)) {
                texto.append(getString(R.string.novedad_logro, l.nombre, l.descripcion)).append('\n');
            }
        }
        return texto.toString().trim();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar(); // al volver a la app puede haber tareas aprobadas o nuevas
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        menu.findItem(R.id.ver_guia).setVisible(true);
        return true;
    }

    /** Guía de bienvenida: la primera vez sola; desde el menú, siempre. */
    private void guia(boolean otraVez) {
        HijoViewModel.Estado e = modelo.estado().getValue();
        int ardilla = Ardilla.dibujo(e == null ? null : e.etapa());
        String clave = "hijo-" + claveFoto;
        Guia.Paso[] pasos = {
                new Guia.Paso(R.string.guia_hijo_cabecera, R.id.cabecera),
                new Guia.Paso(R.string.guia_hijo_tareas, R.id.tareas, R.id.vacio),
                new Guia.Paso(R.string.guia_hijo_tienda, R.id.nav_tienda),
                new Guia.Paso(R.string.guia_hijo_huchas, R.id.nav_huchas),
                new Guia.Paso(R.string.guia_hijo_yo, R.id.nav_yo)};
        if (otraVez) {
            Guia.mostrar(this, clave, ardilla, pasos);
        } else {
            Guia.mostrarSiToca(this, clave, ardilla, pasos);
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
}
