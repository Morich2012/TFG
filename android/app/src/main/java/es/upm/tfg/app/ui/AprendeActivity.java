package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityAprendeBinding;
import es.upm.tfg.app.databinding.DialogoVideoBinding;

/**
 * Aprende. Los vídeos van en filas que se deslizan de lado, una por nivel, con la portada de YouTube.
 * El hijo ve primero los que le recomiendan y los de lo que ya tiene desbloqueado (cada pregunta
 * acertada da puntos) y, debajo, las lecciones de la ardilla para repasarlas. El
 * adulto ve todos los vídeos y los gestiona: añadir los suyos, ocultar, recomendar a un hijo o
 * ponerlos como tarea. Con {@link #MECANICA} solo enseña los de una mecánica (desde una lección).
 */
public class AprendeActivity extends Pantalla {

    static final String MECANICA = "mecanica";

    private ActivityAprendeBinding vista;
    private AdaptadorTarjetas adaptadorCabecera;
    private AdaptadorFilasVideos adaptadorFilas;
    private AdaptadorTarjetas adaptadorLecciones;
    private AprendeViewModel videos;
    private HijoViewModel hijo;
    private boolean adulto;
    private String filtro;
    /** Hijo: 0 = vídeos, 1 = lecciones de Ardi. */
    private int pestana;
    private static final String PESTANA = "pestana";
    /** Cuántos niveles por delante se enseñan con candado (para que vea lo que viene, sin agobiar). */
    private static final int NIVELES_POR_DELANTE = 3;

    static void abrir(Context c, String mecanica) {
        c.startActivity(new Intent(c, AprendeActivity.class).putExtra(MECANICA, mecanica));
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        adulto = sesion.esAdulto();
        filtro = getIntent().getStringExtra(MECANICA);
        vista = ActivityAprendeBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_aprende);

        videos = new ViewModelProvider(this).get(AprendeViewModel.class);
        adaptadorCabecera = new AdaptadorTarjetas(true);
        adaptadorFilas = new AdaptadorFilasVideos(adulto, v -> VideoActivity.abrir(this, v.id),
                adulto ? v -> opciones(v, videos.estado().getValue()) : null);
        adaptadorLecciones = new AdaptadorTarjetas(true);
        vista.lista.setLayoutManager(new LinearLayoutManager(this));
        vista.lista.setAdapter(new ConcatAdapter(adaptadorCabecera, adaptadorFilas, adaptadorLecciones));
        // Las filas de vídeos llegan a los bordes (se ve que hay más a la derecha); el resto, con margen.
        int margen = Math.round(16 * getResources().getDisplayMetrics().density);
        vista.lista.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect r, @NonNull View v, @NonNull RecyclerView lista,
                                       @NonNull RecyclerView.State estado) {
                RecyclerView.ViewHolder fila = lista.getChildViewHolder(v);
                if (!(fila instanceof AdaptadorFilasVideos.Vista)) {
                    r.left = margen;
                    r.right = margen;
                }
            }
        });
        videos.estado().observe(this, e -> {
            guiaTrasCargar(e.cargando, e.error != null);
            pintar();
        });
        videos.aviso().observe(this, a -> {
            var error = a.tomar();
            if (error != null && !error.sesionCaducada()) {
                Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        videos.mensaje().observe(this, m -> {
            String texto = m.tomar();
            if (texto != null) {
                Dialogos.informar(this, getString(R.string.titulo_aprende), texto);
            }
        });
        if (!adulto) {
            hijo = new ViewModelProvider(this).get(HijoViewModel.class);
            hijo.estado().observe(this, e -> {
                if (e.error != null && e.error.sesionCaducada()) {
                    Navegacion.volverAlInicio(this, true);
                    return;
                }
                pintar();
            });
        }
        if (!adulto) {
            pestana = estado == null ? 0 : estado.getInt(PESTANA, 0);
            vista.pestanas.setVisibility(View.VISIBLE);
            vista.pestanas.addTab(vista.pestanas.newTab().setText(R.string.aprende_pestana_videos), pestana == 0);
            vista.pestanas.addTab(vista.pestanas.newTab().setText(R.string.aprende_lecciones), pestana == 1);
            vista.pestanas.addOnTabSelectedListener(new com.google.android.material.tabs.TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(com.google.android.material.tabs.TabLayout.Tab t) {
                    pestana = t.getPosition();
                    pintar();
                    vista.lista.scrollToPosition(0);
                }

                @Override
                public void onTabUnselected(com.google.android.material.tabs.TabLayout.Tab t) {
                }

                @Override
                public void onTabReselected(com.google.android.material.tabs.TabLayout.Tab t) {
                }
            });
        }
        vista.refrescar.setOnRefreshListener(this::cargar);
        if (estado == null) {
            cargar();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putInt(PESTANA, pestana);
    }

    private void cargar() {
        videos.cargar();
        if (hijo != null) {
            hijo.cargar();
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        videos.cargar(); // al volver de un vídeo, para marcarlo como visto o acertado
    }

    private void pintar() {
        AprendeViewModel.Estado e = videos.estado().getValue();
        HijoViewModel.Estado h = hijo == null ? null : hijo.estado().getValue();
        Refresco.poner(vista.refrescar, e.cargando || (h != null && h.cargando));
        var error = e.error != null ? e.error : h == null ? null : h.error;
        vista.error.setVisibility(error == null ? View.GONE : View.VISIBLE);
        vista.error.setText(error == null ? null : error.getMessage());
        List<Tarjeta> cabecera = new ArrayList<>();
        if (adulto) {
            cabecera.add(Tarjeta.de("cabecera", getString(R.string.aprende_adulto_titulo))
                    .detalle(getString(R.string.aprende_adulto_explicacion))
                    .principal(getString(R.string.video_anadir), () -> anadir(e), !e.mecanicas.isEmpty())
                    .crear());
        } else {
            cabecera.add(Tarjeta.de("cabecera", getString(R.string.aprende_videos))
                    .detalle(getString(R.string.aprende_videos_explicacion)).crear());
        }
        // Una fila por nivel, en el orden en que se abren; al hijo, lo recomendado va antes.
        Map<String, Integer> niveles = niveles(adulto ? e.mecanicas : h == null ? null : h.mecanicas);
        List<String> orden = new ArrayList<>(Lecciones.TEXTOS.keySet());
        List<Dto.Video> lista = new ArrayList<>();
        for (Dto.Video v : e.videos) {
            if (filtro == null || filtro.equals(v.mecanica)) {
                lista.add(v);
            }
        }
        lista.sort((a, b) -> {
            int n = Integer.compare(nivel(niveles, a), nivel(niveles, b));
            return n != 0 ? n : Integer.compare(orden.indexOf(a.mecanica), orden.indexOf(b.mecanica));
        });
        List<AdaptadorFilasVideos.Fila> filas = new ArrayList<>();
        int nivelHijo = h == null ? Integer.MAX_VALUE : h.nivel();
        List<Dto.Video> adelantados = new ArrayList<>();
        if (!adulto) {
            List<Dto.Video> recomendados = new ArrayList<>();
            for (Dto.Video v : lista) {
                if (v.recomendado) {
                    recomendados.add(v);
                }
            }
            if (!recomendados.isEmpty()) {
                filas.add(new AdaptadorFilasVideos.Fila("recomendados", getString(R.string.aprende_recomendados),
                        null, recomendados));
                lista.removeAll(recomendados);
            }
            // Lo que sus padres le han abierto antes de tiempo va aparte: si no, a un niño de nivel 2
            // le salía «Nivel 5» y no entendía por qué.
            for (Dto.Video v : lista) {
                int n = nivel(niveles, v);
                if (n != Integer.MAX_VALUE && n > nivelHijo) {
                    adelantados.add(v);
                }
            }
            lista.removeAll(adelantados);
        }
        List<Dto.Video> fila = new ArrayList<>();
        for (int i = 0; i < lista.size(); i++) {
            fila.add(lista.get(i));
            int n = nivel(niveles, lista.get(i));
            if (i + 1 == lista.size() || nivel(niveles, lista.get(i + 1)) != n) {
                filas.add(filaNivel(n, fila));
                fila = new ArrayList<>();
            }
        }
        if (!adelantados.isEmpty()) {
            filas.add(new AdaptadorFilasVideos.Fila("adelantados", getString(R.string.aprende_adelantados),
                    null, adelantados));
        }
        if (filas.isEmpty() && !e.cargando) {
            cabecera.add(Tarjeta.de("sin-videos", getString(R.string.aprende_sin_videos)).crear());
        }
        if (h != null && filtro == null) {
            filas.addAll(proximosNiveles(h.mecanicas, nivelHijo));
        }
        List<Tarjeta> debajo = new ArrayList<>();
        if (h != null) {
            lecciones(debajo, h.mecanicas);
        }
        boolean verLecciones = !adulto && pestana == 1;
        adaptadorCabecera.submitList(verLecciones ? new ArrayList<>() : cabecera);
        adaptadorFilas.submitList(verLecciones ? new ArrayList<>() : filas);
        adaptadorLecciones.submitList(adulto || verLecciones ? debajo : new ArrayList<>());
    }

    /** Nivel mínimo de cada mecánica, según el catálogo que ha llegado del servidor. */
    private static Map<String, Integer> niveles(List<Dto.MecanicaMiembro> mecanicas) {
        Map<String, Integer> r = new HashMap<>();
        if (mecanicas != null) {
            for (Dto.MecanicaMiembro m : mecanicas) {
                r.put(m.codigo, m.nivelMinimo);
            }
        }
        return r;
    }

    /** Sin dato (vídeo de un tema que no viene en el catálogo), al final. */
    private static int nivel(Map<String, Integer> niveles, Dto.Video v) {
        Integer n = niveles.get(v.mecanica);
        return n == null || n < 1 ? Integer.MAX_VALUE : n;
    }

    /** «Nivel 5», los temas de ese nivel (para que se vea qué se aprende en cada uno) y sus vídeos. */
    private AdaptadorFilasVideos.Fila filaNivel(int nivel, List<Dto.Video> delNivel) {
        List<String> temas = new ArrayList<>();
        for (Dto.Video v : delNivel) {
            String tema = v.mecanicaNombre != null ? v.mecanicaNombre : v.concepto;
            if (tema != null && !temas.contains(tema)) {
                temas.add(tema);
            }
        }
        String titulo = nivel == Integer.MAX_VALUE ? getString(R.string.aprende_otros_temas)
                : getString(R.string.aprende_nivel, nivel);
        return new AdaptadorFilasVideos.Fila("nivel-" + nivel, titulo, String.join(" · ", temas), delNivel);
    }

    /**
     * Los próximos niveles que aún no ha alcanzado, en gris y con candado: qué se abre en cada uno (sin
     * vídeos, que llegan al subir). Así ve que hay más por delante y por qué aún no lo tiene.
     */
    private List<AdaptadorFilasVideos.Fila> proximosNiveles(List<Dto.MecanicaMiembro> mecanicas, int nivelHijo) {
        java.util.TreeMap<Integer, List<String>> porNivel = new java.util.TreeMap<>();
        if (mecanicas != null) {
            for (Dto.MecanicaMiembro m : mecanicas) {
                if (!m.desbloqueada() && m.disponible() && m.nivelMinimo > nivelHijo) {
                    porNivel.computeIfAbsent(m.nivelMinimo, k -> new ArrayList<>()).add(m.nombre);
                }
            }
        }
        List<AdaptadorFilasVideos.Fila> r = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> n : porNivel.entrySet()) {
            if (r.size() == NIVELES_POR_DELANTE) {
                break;
            }
            r.add(new AdaptadorFilasVideos.Fila("bloqueado-" + n.getKey(), getString(R.string.aprende_nivel, n.getKey()),
                    getString(R.string.aprende_se_abre, n.getKey(), String.join(", ", n.getValue())),
                    new ArrayList<>(), true));
        }
        return r;
    }

    /** Las lecciones de la ardilla de lo ya desbloqueado, en el orden de las etapas. */
    private void lecciones(List<Tarjeta> tarjetas, List<Dto.MecanicaMiembro> mecanicas) {
        tarjetas.add(Tarjeta.de("explicacion", getString(R.string.aprende_lecciones))
                .detalle(getString(R.string.aprende_explicacion)).crear());
        List<Dto.MecanicaMiembro> lista = mecanicas == null ? new ArrayList<>() : new ArrayList<>(mecanicas);
        List<String> orden = new ArrayList<>(Lecciones.TEXTOS.keySet());
        lista.sort((a, b) -> Integer.compare(orden.indexOf(a.codigo), orden.indexOf(b.codigo)));
        for (Dto.MecanicaMiembro m : lista) {
            if (!m.desbloqueada() || !Lecciones.hay(m.codigo) || (filtro != null && !filtro.equals(m.codigo))) {
                continue;
            }
            tarjetas.add(Tarjeta.de(m.codigo, m.nombre)
                    .icono(Ardilla.dibujo())
                    .detalle(getString(R.string.aprende_concepto, m.concepto))
                    .principal(getString(R.string.aprende_repasar), () -> LeccionActivity.abrir(this,
                            Collections.singletonList(m.codigo), Collections.singletonList(m.nombre)), true)
                    .crear());
        }
    }

    // ---- Adulto

    private void opciones(Dto.Video v, AprendeViewModel.Estado e) {
        List<String> textos = new ArrayList<>();
        List<Runnable> acciones = new ArrayList<>();
        if (!e.hijos.isEmpty()) {
            textos.add(getString(R.string.video_recomendar));
            acciones.add(() -> elegirHijo(v, e.hijos));
            textos.add(getString(R.string.video_tarea));
            acciones.add(() -> ponerTarea(v, e.hijos));
        }
        textos.add(getString(v.oculto ? R.string.video_mostrar : R.string.video_ocultar));
        acciones.add(() -> videos.ocultar(v, !v.oculto));
        if (v.propio) {
            textos.add(getString(R.string.video_borrar));
            acciones.add(() -> Dialogos.confirmar(this, getString(R.string.video_borrar), v.titulo,
                    getString(R.string.video_borrar), () -> videos.borrar(v)));
        }
        new MaterialAlertDialogBuilder(this).setTitle(v.titulo)
                .setItems(textos.toArray(new String[0]), (d, i) -> acciones.get(i).run())
                .setNegativeButton(R.string.cancelar, null).show();
    }

    private void elegirHijo(Dto.Video v, List<Dto.Miembro> hijos) {
        String[] nombres = new String[hijos.size()];
        for (int i = 0; i < nombres.length; i++) {
            nombres[i] = hijos.get(i).nombre;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.video_recomendar)
                .setItems(nombres, (d, i) -> videos.recomendar(v, hijos.get(i)))
                .setNegativeButton(R.string.cancelar, null).show();
    }

    private void ponerTarea(Dto.Video v, List<Dto.Miembro> hijos) {
        String[] nombres = new String[hijos.size()];
        boolean[] elegidos = new boolean[hijos.size()];
        Arrays.fill(elegidos, true);
        for (int i = 0; i < nombres.length; i++) {
            nombres[i] = hijos.get(i).nombre;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.video_tarea_para)
                .setMultiChoiceItems(nombres, elegidos, (d, i, si) -> elegidos[i] = si)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.siguiente, (d, w) -> {
                    List<Long> ids = new ArrayList<>();
                    for (int i = 0; i < elegidos.length; i++) {
                        if (elegidos[i]) {
                            ids.add(hijos.get(i).id);
                        }
                    }
                    if (ids.isEmpty()) {
                        return;
                    }
                    Dialogos.pedirCantidad(this, getString(R.string.video_tarea_recompensa),
                            getString(R.string.video_tarea_explicacion), null, getString(R.string.crear),
                            n -> videos.ponerTarea(v, ids, n), null, null);
                }).show();
    }

    private void anadir(AprendeViewModel.Estado e) {
        DialogoVideoBinding d = DialogoVideoBinding.inflate(getLayoutInflater());
        List<String> nombres = new ArrayList<>();
        for (Dto.MecanicaMiembro m : e.mecanicas) {
            nombres.add(m.nombre + " · " + m.concepto);
        }
        d.tema.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, nombres));
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this).setTitle(R.string.video_anadir)
                .setView(d.getRoot()).setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.anadir, null).show();
        Dialogos.aceptarSiValido(dialogo, () -> {
            int tema = nombres.indexOf(d.tema.getText().toString());
            String enlace = texto(d.enlace.getText());
            String titulo = texto(d.titulo.getText());
            String pregunta = texto(d.pregunta.getText());
            String correcta = texto(d.correcta.getText());
            String mal1 = texto(d.mal1.getText());
            String mal2 = texto(d.mal2.getText());
            boolean algoDePregunta = !(pregunta.isEmpty() && correcta.isEmpty() && mal1.isEmpty() && mal2.isEmpty());
            d.campoTema.setError(tema < 0 ? getString(R.string.video_falta_tema) : null);
            d.campoEnlace.setError(enlace.isEmpty() ? getString(R.string.video_falta_enlace) : null);
            d.campoTitulo.setError(titulo.isEmpty() ? getString(R.string.falta_nombre) : null);
            boolean preguntaMal = algoDePregunta && (pregunta.isEmpty() || correcta.isEmpty() || mal1.isEmpty()
                    || mal2.isEmpty());
            d.campoPregunta.setError(preguntaMal ? getString(R.string.video_pregunta_incompleta) : null);
            if (tema < 0 || enlace.isEmpty() || titulo.isEmpty() || preguntaMal) {
                return false;
            }
            Dto.NuevoVideo v = new Dto.NuevoVideo(e.mecanicas.get(tema).codigo, enlace, titulo);
            if (algoDePregunta) {
                v.pregunta = pregunta;
                v.respuestaCorrecta = correcta;
                v.respuestasIncorrectas = Arrays.asList(mal1, mal2);
            }
            videos.anadir(v);
            return true;
        });
    }

    private static String texto(CharSequence c) {
        return c == null ? "" : c.toString().trim();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(adulto ? R.string.guia_ap_lista_adulto : R.string.guia_ap_lista, R.id.lista)};
    }
}
