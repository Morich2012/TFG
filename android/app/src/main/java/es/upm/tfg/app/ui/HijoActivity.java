package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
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
import es.upm.tfg.app.databinding.ItemHuchaInicioBinding;

/**
 * Inicio del hijo (pestaña Inicio): primero sus tareas de hoy (RF-07); arriba, en pequeño, su ardilla,
 * su nivel y su saldo; debajo, su próxima paga, la hucha que tiene más cerca de la meta y un consejo
 * de la ardilla. Lo demás está en las otras pestañas de la barra inferior.
 */
public class HijoActivity extends Pantalla {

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
        Cambio.refrescar(this);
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
        ArdillaViva.dar(vista.ardilla, false);
        ArdillaViva.dar(vista.ardillaConsejo, true);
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
            Refresco.poner(vista.refrescar, e.cargando);
            if (!e.cargando && e.error == null && e.progreso != null) {
                Precarga.hijo(getApplication(), claveMiembro);
            }
            pintarMonedero(e);
            pintarPaga(e.paga);
            pintarProgreso(e);
            pintarTareas(e);
            adaptador.submitList(e.tareas);
            Dto.Cuenta hucha = pintarHucha(e);
            pintarVideo(e);
            pintarConsejo(e, hucha);
            celebrarNovedades(e);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            if (!e.cargando && e.error == null && e.progreso != null
                    && !celebrando) {
                vista.raiz.post(this::guiaSiToca);
            }
        });
        modelo.felicitaciones().observe(this, this::pintarFelicitacion);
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

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Vuelve desde otra pestaña: marca Inicio y recarga por si algo ha cambiado.
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_inicio);
        modelo.cargar();
    }

    /** Las bellotas del monedero en la cabecera: el número y el logo de la bellota. */
    private void pintarMonedero(HijoViewModel.Estado e) {
        if (e.saldo == null) {
            vista.saldo.setText("—");
            vista.monedero.setContentDescription(null);
            return;
        }
        vista.saldo.setText(Textos.numero(e.saldo));
        vista.monedero.setContentDescription(Monedero.descripcion(this, e.saldo, null));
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
            BarraHijo.avisarRetos(findViewById(R.id.barra_inferior), e.retos);
            BarraHijo.avisarVideos(findViewById(R.id.barra_inferior), e);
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
            vista.faltaNivel.setText(getResources().getQuantityString(R.plurals.faltan_puntos, falta, falta));
            PuntosNivel.alLado(vista.faltaNivel, true);
            avisarPuntos(p);
            vista.zonaNivel.setContentDescription(getResources().getQuantityString(R.plurals.nivel_y_falta, falta,
                    p.nivel, falta, p.nivel + 1));
        }
    }

    /**
     * Si ha ganado puntos de nivel desde la última vez (una tarea aprobada, un vídeo acertado...),
     * la barra crece poco a poco y sale el aviso «+10 ⭐» con el motivo.
     */
    private void avisarPuntos(Dto.Progreso p) {
        var sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            vista.barraNivel.setProgress(p.porcentajeNivel());
            return;
        }
        String clave = sesion.familiaId + "-" + p.miembroId;
        int antes = PuntosNivel.anterior(this, clave);
        PuntosNivel.recordar(this, clave, p.experiencia);
        int ganados = antes < 0 ? 0 : p.experiencia - antes;
        if (ganados <= 0) {
            vista.barraNivel.setProgress(p.porcentajeNivel());
            return;
        }
        vista.barraNivel.setProgressCompat(p.porcentajeNivel(), true);
        var cliente = Navegacion.app(this).cliente();
        cliente.enviar(cliente.api().historialExperiencia(sesion.familiaId, p.miembroId, 0, 5),
                new es.upm.tfg.app.datos.ClienteApi.Resultado<Dto.PaginaEventos>() {
                    @Override
                    public void ok(Dto.PaginaEventos pagina) {
                        PuntosNivel.ganados(HijoActivity.this, ganados, motivo(pagina, ganados));
                    }

                    @Override
                    public void error(es.upm.tfg.app.datos.ErrorApi error) {
                        PuntosNivel.ganados(HijoActivity.this, ganados, null);
                    }
                });
    }

    /** El motivo si es uno solo («Tarea: hacer la cama»); si son varios, cuántas cosas. */
    private String motivo(Dto.PaginaEventos pagina, int ganados) {
        if (pagina == null || pagina.contenido == null || pagina.contenido.isEmpty()) {
            return null;
        }
        int suma = 0;
        int cosas = 0;
        for (Dto.EventoExperiencia ev : pagina.contenido) {
            if (suma >= ganados) {
                break;
            }
            suma += ev.puntos;
            cosas++;
        }
        return cosas <= 1 ? pagina.contenido.get(0).descripcion
                : getResources().getQuantityString(R.plurals.puntos_por_cosas, cosas, cosas);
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

    /**
     * Sus huchas, cada una con un tarro pequeño lleno según lo que lleva (las más avanzadas primero).
     * Devuelve la que tiene más cerca de su meta, para el consejo; null si no tiene ninguna pendiente.
     */
    /**
     * El primer vídeo pendiente: si es la llave de una pantalla, lo dice y, al acertarlo, la abre;
     * si se lo han recomendado, también. Con el número de pendientes en la esquina.
     */
    private void pintarVideo(HijoViewModel.Estado e) {
        List<Dto.Video> pendientes = e.videosPendientes();
        vista.tarjetaVideo.setVisibility(pendientes.isEmpty() ? View.GONE : View.VISIBLE);
        if (pendientes.isEmpty()) {
            return;
        }
        Dto.Video v = pendientes.get(0);
        Class<?> pantalla = Llaves.llave(e.videos, v.mecanica) == v ? Llaves.pantalla(v.mecanica) : null;
        String nombre = pantalla == null ? null : getString(Llaves.nombre(v.mecanica));
        vista.videoPorque.setText(nombre != null ? getString(R.string.video_inicio_llave, nombre)
                : getString(R.string.video_inicio_recomendado));
        vista.videoTitulo.setText(v.titulo);
        vista.videoCuantos.setText(String.valueOf(pendientes.size()));
        vista.videoCuantos.setVisibility(pendientes.size() > 1 ? View.VISIBLE : View.GONE);
        vista.videoVer.setContentDescription(getString(R.string.video_ver) + ": " + v.titulo);
        View.OnClickListener ver = x -> {
            if (pantalla != null) {
                VideoActivity.abrirLlave(this, v.id, pantalla, nombre);
            } else {
                VideoActivity.abrir(this, v.id);
            }
        };
        vista.videoVer.setOnClickListener(ver);
        vista.tarjetaVideo.setOnClickListener(ver);
    }

    private Dto.Cuenta pintarHucha(HijoViewModel.Estado e) {
        List<Dto.Cuenta> huchas = new ArrayList<>(e.huchas);
        huchas.sort((a, b) -> Integer.compare(Consejos.porcentaje(b), Consejos.porcentaje(a)));
        vista.tarjetaHucha.setVisibility(huchas.isEmpty() ? View.GONE : View.VISIBLE);
        vista.huchasTitulo.setText(huchas.size() == 1 ? R.string.tu_hucha_inicio : R.string.tus_huchas_inicio);
        vista.huchasFila.removeAllViews();
        StringBuilder descripcion = new StringBuilder(vista.huchasTitulo.getText());
        for (Dto.Cuenta h : huchas) {
            ItemHuchaInicioBinding f = ItemHuchaInicioBinding.inflate(getLayoutInflater(), vista.huchasFila, false);
            int lleno = Consejos.porcentaje(h);
            f.tarro.estilo(h.icono);
            f.tarro.poner(lleno, h.bloqueadaHasta != null);
            f.tarro.setOnClickListener(v -> f.tarro.agitar());
            f.nombre.setText(h.nombre);
            boolean conMeta = h.meta != null && h.meta > 0;
            f.cuanto.setText(conMeta ? getString(R.string.de_meta, h.saldo, h.meta) : String.valueOf(h.saldo));
            LogoBellota.alLado(f.cuanto, true);
            vista.huchasFila.addView(f.getRoot());
            descripcion.append(". ").append(getString(R.string.tarro_descripcion, h.nombre, lleno));
        }
        if (huchas.size() == 1) {
            // Con una sola hucha, al lado del tarro va lo que le falta (si no, el tarro queda solo).
            Dto.Cuenta h = huchas.get(0);
            ItemHuchaInicioBinding f = ItemHuchaInicioBinding.bind(vista.huchasFila.getChildAt(0));
            f.getRoot().setOrientation(LinearLayout.HORIZONTAL);
            f.getRoot().getLayoutParams().width = ViewGroup.LayoutParams.WRAP_CONTENT;
            f.getRoot().setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(Math.round(16 * getResources().getDisplayMetrics().density));
            LinearLayout textos = new LinearLayout(this);
            textos.setOrientation(LinearLayout.VERTICAL);
            f.getRoot().removeView(f.nombre);
            f.getRoot().removeView(f.cuanto);
            textos.addView(f.nombre);
            textos.addView(f.cuanto);
            f.getRoot().addView(textos, lp);
            f.nombre.setGravity(Gravity.START);
            f.nombre.setTextSize(18);
            f.cuanto.setGravity(Gravity.START);
            f.cuanto.setTextSize(15);
            long falta = Consejos.falta(h);
            f.cuanto.setText(h.meta == null || h.meta <= 0 ? f.cuanto.getText()
                    : falta > 0 ? getString(R.string.de_meta_falta, h.saldo, Textos.monedas(this, h.meta), Textos.faltan(this, falta))
                    : getString(R.string.meta_conseguida));
            // Aquí ya es una frase que dice «bellotas»: sin el logo.
            LogoBellota.alLado(f.cuanto, h.meta == null || h.meta <= 0);
        }
        vista.tarjetaHucha.setContentDescription(descripcion);
        return Consejos.huchaMasCercana(e.huchas);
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

    /**
     * La felicitación más reciente que ya se celebró con confeti y aplausos. Se guarda en las
     * preferencias, no en la pantalla: al girar el móvil Android vuelve a crear la pantalla y, si no,
     * la fiesta sonaría otra vez (y también al volver a abrir la app con ella aún sin leer).
     */
    private long felicitacionCelebrada() {
        return preferencias.getLong("felicitacion-" + claveFoto, -1);
    }

    /** La felicitación sin leer más reciente, dicha por la ardilla; al tocarla se lee y sale la siguiente. */
    private void pintarFelicitacion(List<Dto.Felicitacion> lista) {
        if (lista.isEmpty()) {
            vista.felicitacion.setVisibility(View.GONE);
            return;
        }
        Dto.Felicitacion f = lista.get(0);
        vista.felicitacion.setText(Textos.quienFelicita(this, f) + "\n«" + f.texto + "»\n"
                + getString(R.string.felicitacion_toca));
        vista.felicitacion.setVisibility(View.VISIBLE);
        vista.felicitacion.setOnClickListener(v -> modelo.leer(f));
        if (f.id > felicitacionCelebrada() && !celebrando) {
            preferencias.edit().putLong("felicitacion-" + claveFoto, f.id).apply();
            Sonidos.tocar(this, Sonidos.APLAUSO); // una felicitación: cañón de confeti, aplausos y silbidos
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
                Sonidos.tocar(this, Sonidos.LOGRO);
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
                guiaSiToca();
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
        return true;
    }

    /** El recorrido de bienvenida: la primera vez solo; desde el menú ⋮, siempre. */
    @Override
    protected int presentacionGuia(boolean adulto) {
        return R.string.presentacion_hijo;
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_hijo_cabecera, R.id.cabecera),
                new Guia.Paso(R.string.guia_hijo_tareas, R.id.tareas, R.id.vacio),
                new Guia.Paso(R.string.guia_hijo_video, R.id.tarjeta_video),
                new Guia.Paso(R.string.guia_hijo_hucha, R.id.tarjeta_hucha),
                new Guia.Paso(R.string.guia_hijo_nav_tareas, R.id.nav_tareas),
                new Guia.Paso(R.string.guia_hijo_tienda, R.id.nav_tienda),
                new Guia.Paso(R.string.guia_hijo_huchas, R.id.nav_huchas),
                new Guia.Paso(R.string.guia_hijo_yo, R.id.nav_yo),
                new Guia.Paso(R.string.guia_hijo_menu, R.id.barra)};
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        return Menus.manejar(this, item, modelo::cargar) || super.onOptionsItemSelected(item);
    }
}
