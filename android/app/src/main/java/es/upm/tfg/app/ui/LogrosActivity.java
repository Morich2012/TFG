package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import android.os.Bundle;
import android.view.View;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityLogrosBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * Logros de un hijo (RF-22, RF-23, RF-43): su nivel, cada logro con el concepto financiero que
 * premia (los conseguidos primero, los demás para saber qué falta), de dónde salen sus últimos
 * puntos y, en la familia, quién tiene cada logro. Sin ranking: nadie ve los puntos de otro.
 */
public class LogrosActivity extends Pantalla {

    /** Hijo del que se ven los logros (si lo abre un adulto); si falta, el de la sesión. */
    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";

    private ActivityLogrosBinding vista;
    private LogrosViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityLogrosBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        String nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        setTitle(nombre == null ? getString(R.string.titulo_logros) : getString(R.string.logros_de, nombre));

        modelo = new ViewModelProvider(this).get(LogrosViewModel.class);
        if (getIntent().hasExtra(EXTRA_HIJO)) {
            modelo.hijo(getIntent().getLongExtra(EXTRA_HIJO, -1));
        }
        AdaptadorTarjetas progreso = lista(vista.progreso);
        AdaptadorLogros logros = new AdaptadorLogros();
        vista.logros.setLayoutManager(new GridLayoutManager(this, 2));
        vista.logros.setAdapter(logros);
        AdaptadorTarjetas eventos = lista(vista.eventos);
        AdaptadorHitos hitos = new AdaptadorHitos(codigo -> irAlLogro(logros, codigo));
        vista.hitos.setLayoutManager(new LinearLayoutManager(this));
        vista.hitos.setAdapter(hitos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            List<Tarjeta> cabecera = new ArrayList<>();
            List<Dto.LogroConseguido> lista = new ArrayList<>();
            if (e.progreso != null) {
                cabecera.add(tarjetaNivel(e.progreso, e.mecanicas));
                cabecera.add(tarjetaComoSeGanan());
                lista.addAll(e.progreso.logros);
                cabecera.add(tarjetaCuenta(lista));
            }
            progreso.submitList(cabecera);
            logros.submitList(lista);
            eventos.submitList(tarjetasEventos(e.eventos));
            hitos.mostrar(e.hitos, e.nombres, e.avatares);
            int medallas = 0;
            for (Dto.HitoFamiliar h : e.hitos) {
                medallas += h.conseguidoPor == null ? 0 : h.conseguidoPor.size();
            }
            vista.familiaExplicacion.setText(medallas == 0 ? getString(R.string.en_la_familia_explicacion)
                    : getResources().getQuantityString(R.plurals.familia_medallas, medallas, medallas));
            vista.sinEventos.setVisibility(!e.cargando && e.error == null && e.eventos.isEmpty()
                    ? View.VISIBLE : View.GONE);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private AdaptadorTarjetas lista(RecyclerView r) {
        AdaptadorTarjetas a = new AdaptadorTarjetas();
        r.setLayoutManager(new LinearLayoutManager(this));
        r.setAdapter(a);
        return a;
    }

    /** Su nivel, la barra hasta el siguiente y lo que se abre al llegar. */
    private Tarjeta tarjetaNivel(Dto.Progreso p, List<Dto.MecanicaMiembro> mecanicas) {
        int falta = Math.max(0, p.experienciaSiguienteNivel - p.experiencia);
        StringBuilder detalle = new StringBuilder(
                getResources().getQuantityString(R.plurals.falta_para_nivel, falta, falta, p.nivel + 1));
        String proximo = proximo(p.nivel, mecanicas);
        if (proximo != null) {
            detalle.append("\n").append(proximo);
        }
        if (p.nombreEtapa != null) {
            detalle.append("\n").append(getString(R.string.etapa_actual, p.etapa, p.nombreEtapa));
        }
        return Tarjeta.de("nivel", getString(R.string.nivel_n, p.nivel))
                .cifraXp(getResources().getQuantityString(R.plurals.puntos_xp, p.experiencia, p.experiencia))
                .detalle(detalle.toString())
                .progreso(p.porcentajeNivel())
                .crear();
    }

    /** «En el nivel 3 se abre: Hucha solidaria», el siguiente nivel en que se abre algo. */
    private String proximo(int nivel, List<Dto.MecanicaMiembro> mecanicas) {
        int siguiente = Integer.MAX_VALUE;
        for (Dto.MecanicaMiembro m : mecanicas) {
            if (!m.desbloqueada() && m.disponible() && m.nivelMinimo > nivel) {
                siguiente = Math.min(siguiente, m.nivelMinimo);
            }
        }
        if (siguiente == Integer.MAX_VALUE) {
            return null;
        }
        List<String> nombres = new ArrayList<>();
        for (Dto.MecanicaMiembro m : mecanicas) {
            if (!m.desbloqueada() && m.disponible() && m.nivelMinimo == siguiente) {
                nombres.add(m.nombre);
            }
        }
        return getString(R.string.nivel_se_abre, siguiente, String.join(", ", nombres));
    }

    /**
     * Cómo se ganan los puntos de nivel, con lo que da cada cosa: lo que más da es ahorrar y esperar,
     * no hacer muchas tareas (las tareas dan poco y solo 3 al día).
     */
    private Tarjeta tarjetaComoSeGanan() {
        return Tarjeta.de("como", getString(R.string.como_se_ganan_titulo))
                .detalle(getString(R.string.como_se_ganan))
                .icono(R.drawable.ic_xp)
                .crear();
    }

    /**
     * Sube hasta la medalla de un logro en la rejilla y la hace botar un momento, para que se vea
     * cuál es y lo que hay que hacer para conseguirla.
     */
    private void irAlLogro(AdaptadorLogros logros, String codigo) {
        int posicion = -1;
        for (int i = 0; i < logros.getCurrentList().size(); i++) {
            if (logros.getCurrentList().get(i).codigo.equals(codigo)) {
                posicion = i;
                break;
            }
        }
        RecyclerView.ViewHolder fila = posicion < 0 ? null : vista.logros.findViewHolderForAdapterPosition(posicion);
        if (fila == null) {
            return;
        }
        View medalla = fila.itemView;
        int y = vista.logros.getTop() + medalla.getTop() - Math.round(16 * getResources().getDisplayMetrics().density);
        vista.desliza.smoothScrollTo(0, Math.max(0, y));
        medalla.postDelayed(() -> {
            medalla.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
                return;
            }
            medalla.animate().scaleX(1.08f).scaleY(1.08f).setDuration(180).withEndAction(() ->
                    medalla.animate().scaleX(1f).scaleY(1f).setDuration(260)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start()).start();
        }, 450);
    }

    /** «Medallas: 6 de 18», con una barra. */
    private Tarjeta tarjetaCuenta(List<Dto.LogroConseguido> lista) {
        int tiene = 0;
        for (Dto.LogroConseguido l : lista) {
            if (l.conseguidoEn != null) {
                tiene++;
            }
        }
        return Tarjeta.de("cuenta", getString(R.string.logros_cuenta_titulo))
                .cifra(getString(R.string.logros_cuenta, tiene, lista.size()))
                .detalle(getString(R.string.logros_cuenta_detalle))
                .progreso(lista.isEmpty() ? 0 : tiene * 100 / lista.size(), R.color.acento)
                .icono(R.drawable.ic_estrella)
                .crear();
    }

    /**
     * De dónde salen los puntos, resumido: una fila por tipo («Tareas hechas: 6 veces, +30 puntos»),
     * de la que más puntos ha dado a la que menos, con su icono.
     */
    private List<Tarjeta> tarjetasEventos(List<Dto.EventoExperiencia> lista) {
        Map<String, int[]> porTipo = new LinkedHashMap<>(); // tipo → {veces, puntos}
        for (Dto.EventoExperiencia ev : lista) {
            int[] v = porTipo.computeIfAbsent(tipoPuntos(ev.motivo), k -> new int[2]);
            v[0]++;
            v[1] += ev.puntos;
        }
        List<Map.Entry<String, int[]>> orden = new ArrayList<>(porTipo.entrySet());
        orden.sort((x, y) -> Integer.compare(y.getValue()[1], x.getValue()[1]));
        List<Tarjeta> tarjetas = new ArrayList<>();
        for (Map.Entry<String, int[]> e : orden) {
            int veces = e.getValue()[0];
            int puntos = e.getValue()[1];
            Tarjeta.Builder b = Tarjeta.de("puntos-" + e.getKey(), nombrePuntos(e.getKey()))
                    .cifraXp(getResources().getQuantityString(R.plurals.mas_puntos_texto, puntos, puntos))
                    .detalle(getResources().getQuantityString("LOGRO".equals(e.getKey()) ? R.plurals.medallas
                            : R.plurals.veces, veces, veces));
            if ("LOGRO".equals(e.getKey())) {
                b.icono(R.drawable.ic_estrella);
            } else {
                b.iconoTenido(iconoPuntos(e.getKey()), R.color.primario);
            }
            tarjetas.add(b.crear());
        }
        return tarjetas;
    }

    /** Los logros van todos juntos («Medallas»); lo demás, por su motivo. */
    static String tipoPuntos(String motivo) {
        return motivo == null ? "" : motivo.startsWith("LOGRO_") ? "LOGRO" : motivo;
    }

    private String nombrePuntos(String tipo) {
        switch (tipo) {
            case "TAREA_APROBADA": return getString(R.string.puntos_tareas);
            case "LOGRO": return getString(R.string.puntos_logros);
            case "AHORRO_SEMANAL": return getString(R.string.puntos_ahorro);
            case "META_CUMPLIDA": return getString(R.string.puntos_meta);
            case "INTERES_COBRADO": return getString(R.string.puntos_interes);
            case "PRESUPUESTO_CUMPLIDO": return getString(R.string.puntos_presupuesto);
            case "RETO_SUPERADO": return getString(R.string.puntos_reto);
            case "ESPERA_CUMPLIDA": return getString(R.string.puntos_espera);
            case "VIDEO_ACERTADO": return getString(R.string.puntos_video);
            case "COMPARACION_ACERTADA": return getString(R.string.puntos_comparar);
            default: return getString(R.string.puntos_otros);
        }
    }

    private static int iconoPuntos(String tipo) {
        switch (tipo) {
            case "TAREA_APROBADA": return R.drawable.ic_nav_tareas;
            case "AHORRO_SEMANAL": return R.drawable.ic_nav_huchas;
            case "META_CUMPLIDA": return R.drawable.ic_hecho;
            case "INTERES_COBRADO": return R.drawable.ic_grafica;
            case "PRESUPUESTO_CUMPLIDO": return R.drawable.ic_presupuesto;
            case "RETO_SUPERADO": return R.drawable.ic_reto;
            case "ESPERA_CUMPLIDA": return R.drawable.ic_candado;
            case "VIDEO_ACERTADO": return R.drawable.ic_video;
            case "COMPARACION_ACERTADA": return R.drawable.ic_comparar;
            default: return R.drawable.ic_mas;
        }
    }
}
