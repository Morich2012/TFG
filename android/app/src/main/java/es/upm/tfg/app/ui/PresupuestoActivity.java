package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityPresupuestoBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Presupuestos;

/**
 * Presupuesto semanal (RF-21, CU-24): el hijo reparte lo que piensa gastar esta semana o la
 * siguiente entre categorías y ve cuánto lleva de cada partida. Arriba, cómo le fue la semana
 * pasada. Desde la ficha del hijo, los padres lo ven sin poder cambiarlo.
 */
public class PresupuestoActivity extends AppCompatActivity {

    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";

    private ActivityPresupuestoBinding vista;
    private PresupuestoViewModel modelo;
    private boolean soloVer;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityPresupuestoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        String nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        setTitle(nombre == null ? getString(R.string.titulo_presupuesto) : getString(R.string.presupuesto_de, nombre));

        modelo = new ViewModelProvider(this).get(PresupuestoViewModel.class);
        soloVer = getIntent().hasExtra(EXTRA_HIJO);
        if (soloVer) {
            modelo.hijo(getIntent().getLongExtra(EXTRA_HIJO, -1));
        }
        AdaptadorTarjetas actual = new AdaptadorTarjetas();
        AdaptadorTarjetas siguiente = new AdaptadorTarjetas();
        vista.actual.setLayoutManager(new LinearLayoutManager(this));
        vista.actual.setAdapter(actual);
        vista.siguiente.setLayoutManager(new LinearLayoutManager(this));
        vista.siguiente.setAdapter(siguiente);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            String pasada = textoPasada(e.pasada);
            vista.pasada.setVisibility(pasada == null ? View.GONE : View.VISIBLE);
            vista.pasada.setText(pasada);
            actual.submitList(semana(e, e.actual, "actual", true));
            siguiente.submitList(semana(e, e.siguiente, PresupuestoViewModel.semanaSiguiente(), false));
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
    protected void onRestart() {
        super.onRestart();
        modelo.cargar();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private String textoPasada(Dto.Presupuesto p) {
        if (p == null || p.cumplido == null) {
            return null;
        }
        return getString(p.cumplido ? R.string.presupuesto_pasada_cumplida : R.string.presupuesto_pasada_no);
    }

    /** Una cabecera con el estado de la semana y una tarjeta por partida. */
    private List<Tarjeta> semana(PresupuestoViewModel.Estado e, Dto.Presupuesto p, String semana, boolean esActual) {
        List<Tarjeta> lista = new ArrayList<>();
        String titulo = getString(esActual ? R.string.esta_semana : R.string.semana_que_viene);
        Tarjeta.Builder cabecera = Tarjeta.de("cabecera-" + semana, titulo);
        if (p == null) {
            cabecera.detalle(getString(soloVer ? R.string.presupuesto_sin_adulto : R.string.presupuesto_sin));
        } else {
            cabecera.cifra(getString(R.string.presupuesto_total, Textos.monedas(this, Presupuestos.total(p))))
                    .detalle(estado(p, esActual));
        }
        if (!soloVer) {
            cabecera.principal(getString(p == null ? R.string.presupuesto_hacer : R.string.cambiar),
                    () -> editar(e, p, semana, esActual), true);
        }
        lista.add(cabecera.crear());
        if (p != null) {
            for (Dto.PartidaPresupuesto x : p.partidas) {
                lista.add(Tarjeta.de(semana + "-" + x.categoria.id, x.categoria.nombre)
                        .cifra(getString(R.string.presupuesto_gastado, Textos.monedas(this, x.gastado),
                                Textos.monedas(this, x.limite)))
                        .detalle(detalle(x))
                        .progreso(Presupuestos.barra(x))
                        .crear());
            }
        }
        return lista;
    }

    private String estado(Dto.Presupuesto p, boolean esActual) {
        String texto = getString(esActual ? R.string.presupuesto_abierto : R.string.presupuesto_futuro);
        if (esActual && !p.cuentaParaLogros) {
            texto += "\n" + getString(R.string.presupuesto_no_cuenta);
        }
        return texto;
    }

    private String detalle(Dto.PartidaPresupuesto x) {
        if (x.gastado > x.limite) {
            return x.limite == 0 ? getString(R.string.presupuesto_sin_partida)
                    : getString(R.string.presupuesto_te_pasas, Textos.monedas(this, x.gastado - x.limite));
        }
        long queda = x.limite - x.gastado;
        String texto = getString(R.string.presupuesto_queda, Textos.monedas(this, queda));
        if (Presupuestos.barra(x) >= Presupuestos.AVISO_PORCENTAJE) {
            texto += " " + getString(R.string.presupuesto_cuidado);
        }
        return texto;
    }

    /**
     * Un campo por categoría con su límite; vacío = sin partida. En la semana en curso solo se
     * pueden bajar (lo comprueba el servidor; aquí se explica).
     */
    private void editar(PresupuestoViewModel.Estado e, Dto.Presupuesto p, String semana, boolean esActual) {
        int margen = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout campos = new LinearLayout(this);
        campos.setOrientation(LinearLayout.VERTICAL);
        campos.setPadding(margen, margen / 3, margen, 0);
        TextView ayuda = new TextView(this);
        ayuda.setText(esActual && p != null ? R.string.presupuesto_solo_bajar : R.string.presupuesto_ayuda);
        campos.addView(ayuda);
        List<TextInputEditText> entradas = new ArrayList<>();
        for (Dto.Categoria c : e.categorias) {
            TextInputLayout capa = new TextInputLayout(this);
            capa.setHint(c.nombre);
            TextInputEditText entrada = new TextInputEditText(capa.getContext());
            entrada.setInputType(InputType.TYPE_CLASS_NUMBER);
            Dto.PartidaPresupuesto x = p == null ? null : Presupuestos.partida(p, c.id);
            if (x != null) {
                entrada.setText(String.valueOf(x.limite));
            }
            capa.addView(entrada);
            campos.addView(capa);
            entradas.add(entrada);
        }
        ScrollView desplazable = new ScrollView(this);
        desplazable.addView(campos);
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(esActual ? R.string.esta_semana : R.string.semana_que_viene))
                .setView(desplazable)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            List<Dto.PartidaNueva> partidas = new ArrayList<>();
            for (int i = 0; i < entradas.size(); i++) {
                CharSequence texto = entradas.get(i).getText();
                if (texto == null || texto.toString().trim().isEmpty()) {
                    continue;
                }
                long limite = Dialogos.numero(texto);
                if (limite < 0) {
                    entradas.get(i).setError(getString(R.string.presupuesto_limite_invalido));
                    return false;
                }
                partidas.add(new Dto.PartidaNueva(e.categorias.get(i).id, limite));
            }
            if (partidas.isEmpty()) {
                Toast.makeText(this, R.string.presupuesto_vacio, Toast.LENGTH_LONG).show();
                return false;
            }
            modelo.definir(semana, partidas);
            return true;
        });
    }
}
