package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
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
public class LogrosActivity extends AppCompatActivity {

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
        AdaptadorTarjetas hitos = lista(vista.hitos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            List<Tarjeta> cabecera = new ArrayList<>();
            List<Dto.LogroConseguido> lista = new ArrayList<>();
            if (e.progreso != null) {
                cabecera.add(tarjetaNivel(e.progreso));
                lista.addAll(e.progreso.logros);
                cabecera.add(tarjetaCuenta(lista));
            }
            progreso.submitList(cabecera);
            logros.submitList(lista);
            eventos.submitList(tarjetasEventos(e.eventos));
            hitos.submitList(tarjetasHitos(e.hitos, e.nombres));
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

    private Tarjeta tarjetaNivel(Dto.Progreso p) {
        int falta = Math.max(0, p.experienciaSiguienteNivel - p.experiencia);
        return Tarjeta.de("nivel", getString(R.string.nivel_n, p.nivel))
                .cifra(getResources().getQuantityString(R.plurals.puntos_xp, p.experiencia, p.experiencia))
                .detalle(getResources().getQuantityString(R.plurals.falta_para_nivel, falta, falta, p.nivel + 1)
                        + (p.nombreEtapa == null ? "" : "\n" + getString(R.string.etapa_actual, p.etapa, p.nombreEtapa)))
                .progreso(p.porcentajeNivel())
                .crear();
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

    private List<Tarjeta> tarjetasEventos(List<Dto.EventoExperiencia> lista) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        int i = 0;
        for (Dto.EventoExperiencia ev : lista) {
            tarjetas.add(Tarjeta.de("evento-" + i++, ev.descripcion)
                    .cifra(getString(R.string.mas_puntos, ev.puntos))
                    .detalle(Textos.fecha(ev.creadoEn))
                    .crear());
        }
        return tarjetas;
    }

    /** Solo los logros que alguien tiene: «Primer sueldo: Lucía. Le falta a Pablo». */
    private List<Tarjeta> tarjetasHitos(List<Dto.HitoFamiliar> lista, Map<Long, String> nombres) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        for (Dto.HitoFamiliar h : lista) {
            if (h.conseguidoPor == null || h.conseguidoPor.isEmpty()) {
                continue;
            }
            String detalle = getString(R.string.hito_lo_tienen, nombres(h.conseguidoPor, nombres));
            if (h.faltan != null && !h.faltan.isEmpty()) {
                detalle += "\n" + getString(R.string.hito_falta, nombres(h.faltan, nombres));
            }
            tarjetas.add(Tarjeta.de("hito-" + h.logro.codigo, h.logro.nombre).detalle(detalle).crear());
        }
        return tarjetas;
    }

    private static String nombres(List<Long> ids, Map<Long, String> nombres) {
        List<String> texto = new ArrayList<>();
        for (Long id : ids) {
            String n = nombres.get(id);
            if (n != null) {
                texto.add(n);
            }
        }
        return String.join(", ", texto);
    }
}
