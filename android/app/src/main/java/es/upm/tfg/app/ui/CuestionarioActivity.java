package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.radiobutton.MaterialRadioButton;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityCuestionarioBinding;
import es.upm.tfg.app.datos.Cuestionarios;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Cuestionario de conocimientos (RF-44, CU-29) para hijos y adultos: una pregunta cada vez, sin
 * decir cuál es la buena (se repite al final y la comparación tiene que valer), y después los
 * aciertos por área. Un adulto ve además los resultados de cada miembro de la familia.
 */
public class CuestionarioActivity extends AppCompatActivity {

    private ActivityCuestionarioBinding vista;
    private CuestionarioViewModel modelo;
    /** Pregunta pintada ahora, para no rehacer los botones de opción si no cambia. */
    private int pintada = -1;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityCuestionarioBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_cuestionario);

        modelo = new ViewModelProvider(this).get(CuestionarioViewModel.class);
        AdaptadorTarjetas mios = lista(vista.mios);
        AdaptadorTarjetas familia = lista(vista.familia);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.empezar.setOnClickListener(v -> modelo.empezar());
        vista.anterior.setOnClickListener(v -> modelo.ir(modelo.estado().getValue().pregunta - 1));
        vista.siguiente.setOnClickListener(v -> siguiente());

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            boolean respondiendo = e.respondiendo();
            vista.refrescar.setEnabled(!respondiendo);
            vista.panelPregunta.setVisibility(respondiendo ? View.VISIBLE : View.GONE);
            if (respondiendo) {
                pintarPregunta(e);
            } else {
                pintada = -1;
            }
            pintarPortada(e, respondiendo);

            List<Tarjeta> propias = respondiendo ? new ArrayList<>() : tarjetasPropias(e.turno);
            mios.submitList(propias);
            vista.tituloMios.setVisibility(propias.isEmpty() ? View.GONE : View.VISIBLE);
            List<Tarjeta> deLaFamilia = respondiendo || !modelo.adulto ? new ArrayList<>() : tarjetasFamilia(e);
            familia.submitList(deLaFamilia);
            int verFamilia = deLaFamilia.isEmpty() ? View.GONE : View.VISIBLE;
            vista.tituloFamilia.setVisibility(verFamilia);
            vista.explicacionFamilia.setVisibility(verFamilia);
        });
        modelo.resultado().observe(this, u -> {
            Dto.IntentoResultado r = u.tomar();
            if (r != null) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(getString(R.string.has_acertado, r.aciertos, r.total))
                        .setMessage(Cuestionarios.FINAL.equals(r.momento) ? R.string.resultado_final_mensaje
                                : R.string.resultado_inicial_mensaje)
                        .setPositiveButton(R.string.aceptar, null)
                        .show();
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

    private void siguiente() {
        CuestionarioViewModel.Estado e = modelo.estado().getValue();
        if (modelo.elegida(e.pregunta) < 0) {
            Toast.makeText(this, R.string.elige_una_respuesta, Toast.LENGTH_SHORT).show();
            return;
        }
        if (e.pregunta < e.cuestionario.preguntas.size() - 1) {
            modelo.ir(e.pregunta + 1);
            return;
        }
        int falta = modelo.sinResponder();
        if (falta >= 0) {
            modelo.ir(falta);
            Toast.makeText(this, R.string.elige_una_respuesta, Toast.LENGTH_SHORT).show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.enviar_respuestas)
                .setMessage(R.string.enviar_respuestas_mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.enviar, (d, w) -> modelo.enviar())
                .show();
    }

    private void pintarPortada(CuestionarioViewModel.Estado e, boolean respondiendo) {
        Cuestionarios.Turno t = e.turno;
        if (respondiendo || t == null || e.cuestionario == null || t.terminado()) {
            vista.portada.setVisibility(View.GONE);
            return;
        }
        vista.portada.setVisibility(View.VISIBLE);
        int preguntas = e.cuestionario.preguntas.size();
        if (Cuestionarios.INICIAL.equals(t.momento)) {
            vista.explicacion.setText(getResources().getQuantityString(modelo.adulto
                    ? R.plurals.cuestionario_inicial_adulto : R.plurals.cuestionario_inicial_hijo, preguntas, preguntas));
        } else if (Cuestionarios.FINAL.equals(t.momento)) {
            vista.explicacion.setText(R.string.cuestionario_final);
        } else {
            vista.explicacion.setText(getString(R.string.cuestionario_esperar, Textos.fecha(t.finalDesde.toString())));
        }
        vista.empezar.setVisibility(t.momento == null ? View.GONE : View.VISIBLE);
        vista.empezar.setText(modelo.elegida(0) >= 0 ? R.string.seguir : R.string.empezar);
    }

    private void pintarPregunta(CuestionarioViewModel.Estado e) {
        int n = e.pregunta;
        int total = e.cuestionario.preguntas.size();
        Dto.Pregunta p = e.cuestionario.preguntas.get(n);
        vista.contador.setText(getString(R.string.pregunta_n_de, n + 1, total,
                p.habito() ? getString(R.string.tus_habitos) : Textos.areaPisa(this, p.areaPisa)));
        vista.avance.setProgress((n + 1) * 100 / total);
        vista.anterior.setEnabled(n > 0);
        vista.siguiente.setText(n == total - 1 ? R.string.enviar : R.string.siguiente);
        if (pintada == n) {
            return;
        }
        pintada = n;
        vista.enunciado.setText(p.enunciado);
        vista.opciones.setOnCheckedChangeListener(null);
        vista.opciones.removeAllViews();
        int elegida = modelo.elegida(n);
        for (int i = 0; i < p.opciones.size(); i++) {
            RadioButton b = new MaterialRadioButton(this);
            b.setId(View.generateViewId());
            b.setTag(i);
            b.setText(p.opciones.get(i));
            b.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            vista.opciones.addView(b);
            if (i == elegida) {
                b.setChecked(true);
            }
        }
        vista.opciones.setOnCheckedChangeListener((grupo, id) -> {
            View boton = grupo.findViewById(id);
            if (boton != null) {
                modelo.elegir(pintada, (int) boton.getTag());
            }
        });
    }

    /** Las dos veces del miembro de la sesión; en la final, cuánto ha cambiado. */
    private List<Tarjeta> tarjetasPropias(Cuestionarios.Turno t) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        if (t == null || t.inicial == null) {
            return tarjetas;
        }
        tarjetas.add(Tarjeta.de("inicial", getString(R.string.al_empezar))
                .cifra(getString(R.string.aciertos_de, t.inicial.aciertos, t.inicial.total))
                .detalle(areas(t.inicial, null) + "\n" + Textos.fecha(t.inicial.respondidoEn))
                .progreso(t.inicial.aciertos * 100 / t.inicial.total)
                .crear());
        if (t.fin != null) {
            tarjetas.add(Tarjeta.de("final", getString(R.string.al_final))
                    .cifra(getString(R.string.aciertos_mejora, t.fin.aciertos, t.fin.total,
                            t.fin.aciertos - t.inicial.aciertos))
                    .detalle(areas(t.fin, t.inicial) + "\n" + Textos.fecha(t.fin.respondidoEn))
                    .progreso(t.fin.aciertos * 100 / t.fin.total)
                    .crear());
        }
        return tarjetas;
    }

    /** Para el adulto: cada otro miembro, con sus aciertos al empezar y al final, o que falta. */
    private List<Tarjeta> tarjetasFamilia(CuestionarioViewModel.Estado e) {
        Map<Long, String> nombres = new LinkedHashMap<>();
        for (Long id : new TreeSet<>(e.nombres.keySet())) {
            nombres.put(id, e.nombres.get(id));
        }
        List<Tarjeta> tarjetas = new ArrayList<>();
        for (Map.Entry<Long, String> m : nombres.entrySet()) {
            long id = m.getKey();
            if (id == modelo.miembroId) {
                continue;
            }
            Dto.IntentoResultado inicial = buscar(e.resultados, id, Cuestionarios.INICIAL);
            Dto.IntentoResultado fin = buscar(e.resultados, id, Cuestionarios.FINAL);
            Tarjeta.Builder b = Tarjeta.de("miembro-" + id, m.getValue());
            if (inicial == null) {
                b.cifra(getString(R.string.sin_responder));
            } else if (fin == null) {
                b.cifra(getString(R.string.inicial_sin_final, inicial.aciertos, inicial.total))
                        .detalle(areas(inicial, null));
            } else {
                b.cifra(getString(R.string.inicial_y_final, inicial.aciertos, inicial.total, fin.aciertos, fin.total))
                        .detalle(areas(fin, inicial));
            }
            tarjetas.add(b.crear());
        }
        return tarjetas;
    }

    /** Los resultados de un miembro, del cuestionario que sea (cada uno hace el de su rol). */
    private static Dto.IntentoResultado buscar(List<Dto.IntentoResultado> lista, long miembro, String momento) {
        Dto.IntentoResultado r = Cuestionarios.buscar(lista, miembro, Cuestionarios.HIJOS, momento);
        return r != null ? r : Cuestionarios.buscar(lista, miembro, Cuestionarios.ADULTOS, momento);
    }

    /**
     * Una línea por área: «Riesgo y recompensa: 1 de 3», o «1 → 3 de 3» si hay con qué comparar; y al
     * final la puntuación de hábitos.
     */
    private String areas(Dto.IntentoResultado r, Dto.IntentoResultado antes) {
        List<String> lineas = new ArrayList<>();
        Map<String, Dto.AciertosArea> porArea = r.porArea == null ? Collections.emptyMap() : r.porArea;
        for (String area : new String[] {"DT", "PG", "RR", "PF"}) {
            Dto.AciertosArea a = porArea.get(area);
            if (a == null) {
                continue;
            }
            Dto.AciertosArea previo = antes == null || antes.porArea == null ? null : antes.porArea.get(area);
            String nombre = Textos.areaPisa(this, area);
            lineas.add(previo == null ? getString(R.string.aciertos_area, nombre, a.aciertos, a.total)
                    : getString(R.string.aciertos_area_cambio, nombre, previo.aciertos, a.aciertos, a.total));
        }
        if (r.habitos != null) {
            Dto.Habitos previos = antes == null ? null : antes.habitos;
            lineas.add(previos == null ? getString(R.string.habitos_puntos, r.habitos.puntos, r.habitos.maximo)
                    : getString(R.string.habitos_cambio, previos.puntos, r.habitos.puntos, r.habitos.maximo));
        }
        return String.join("\n", lineas);
    }
}
