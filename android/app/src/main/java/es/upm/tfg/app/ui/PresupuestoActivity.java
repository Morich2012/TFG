package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityPresupuestoBinding;
import es.upm.tfg.app.databinding.DialogoRepartirBinding;
import es.upm.tfg.app.databinding.FilaApartadoBinding;
import es.upm.tfg.app.databinding.ItemApartadoBinding;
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
    /** Lo que quedaba en cada montón la última vez que se pintó, para que al gastar se vea bajar. */
    private final Map<String, Long> quedabaAntes = new HashMap<>();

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
            Ayuda.marcar(vista.explicacion, R.string.presupuesto_explicacion_adulto);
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
            pintarReparto(e);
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

    /**
     * Cómo le fue la semana pasada. Al hijo se lo dice la ardilla (qué sobres cumplió, en cuál se pasó
     * y qué probar esta semana); a los padres, una frase.
     */
    private String textoPasada(Dto.Presupuesto p) {
        if (p == null || p.cumplido == null) {
            return null;
        }
        if (soloVer) {
            return getString(p.cumplido ? R.string.presupuesto_pasada_cumplida : R.string.presupuesto_pasada_no);
        }
        Presupuestos.Resumen r = Presupuestos.resumen(p);
        if (r.pasados.isEmpty()) {
            return getString(R.string.cierre_cumplido);
        }
        Dto.PartidaPresupuesto peor = r.pasados.get(0);
        String exceso = Textos.monedas(this, peor.gastado - peor.limite);
        return r.cumplidos.isEmpty() ? getString(R.string.cierre_pasado, exceso, peor.categoria.nombre)
                : getString(R.string.cierre_parcial, String.join("», «", r.cumplidos), exceso, peor.categoria.nombre);
    }

    /** Una cabecera con el estado de la semana y un sobre por partida. */
    private List<Tarjeta> semana(PresupuestoViewModel.Estado e, Dto.Presupuesto p, String semana, boolean esActual) {
        List<Tarjeta> lista = new ArrayList<>();
        String titulo = getString(esActual ? R.string.esta_semana : R.string.semana_que_viene);
        Tarjeta.Builder cabecera = Tarjeta.de("cabecera-" + semana, titulo);
        if (p == null) {
            cabecera.detalle(getString(soloVer ? R.string.presupuesto_sin_adulto : R.string.presupuesto_sin));
        } else {
            cabecera.cifra(getString(R.string.presupuesto_total, Textos.monedas(this, Presupuestos.total(p))))
                    .detalle(estado(p, esActual));
            if (esActual && !soloVer) {
                int dias = Presupuestos.diasQuedan(LocalDate.now());
                cabecera.ardilla(getString(R.string.resumen_semana, Textos.monedas(this, Presupuestos.gastado(p)),
                        Textos.numero(Presupuestos.total(p)),
                        getResources().getQuantityString(R.plurals.quedan_dias, dias, dias)));
            }
        }
        if (!soloVer) {
            cabecera.principal(getString(p == null ? R.string.presupuesto_hacer : R.string.cambiar),
                    () -> repartir(e, p, semana, esActual), true);
        }
        lista.add(cabecera.crear());
        if (p != null) {
            for (Dto.PartidaPresupuesto x : p.partidas) {
                String aviso = esActual && !soloVer ? avisoSobre(x) : null;
                lista.add(Tarjeta.de(semana + "-" + x.categoria.id, x.categoria.nombre)
                        .icono(Iconos.categoria(x.categoria.icono), R.drawable.fondo_icono)
                        // Corta («3 de 10»): con «monedas» dos veces no cabe el nombre del sobre.
                        .cifra(getString(R.string.presupuesto_gastado, String.valueOf(x.gastado),
                                String.valueOf(x.limite)))
                        .detalle(detalle(x, aviso == null))
                        .progreso(Presupuestos.barra(x), colorSobre(x))
                        .ardilla(aviso)
                        .crear());
            }
        }
        return lista;
    }

    /**
     * «Lo que te queda esta semana»: un montón por apartado con lo que le queda (baja al gastar) y,
     * al final, lo que sobró de la paga para ahorrar. Tocar un montón hace saltar sus bellotas.
     */
    private void pintarReparto(PresupuestoViewModel.Estado e) {
        Dto.Presupuesto p = e.actual;
        vista.reparto.setVisibility(p == null || p.partidas.isEmpty() ? View.GONE : View.VISIBLE);
        if (p == null) {
            return;
        }
        vista.repartoDetalle.setText(R.string.reparto_detalle);
        vista.apartados.removeAllViews();
        for (Dto.PartidaPresupuesto x : p.partidas) {
            if (x.limite <= 0) {
                continue;
            }
            long queda = Math.max(0, x.limite - x.gastado);
            apartado("c" + x.categoria.id, Iconos.categoria(x.categoria.icono), x.categoria.nombre, queda,
                    getString(R.string.reparto_apartado, x.categoria.nombre, Textos.monedas(this, queda)));
        }
        long sobra = e.pagaSemanal - Presupuestos.total(p);
        if (e.pagaSemanal > 0 && sobra > 0) {
            String nombre = getString(R.string.reparto_sobra);
            ItemApartadoBinding b = apartado("sobra", R.drawable.ic_nav_huchas, nombre, sobra,
                    nombre + ": " + Textos.monedas(this, sobra));
            b.icono.setImageTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.primario)));
        }
    }

    private ItemApartadoBinding apartado(String clave, int icono, String nombre, long cantidad, String descripcion) {
        ItemApartadoBinding b = ItemApartadoBinding.inflate(getLayoutInflater(), vista.apartados, true);
        b.icono.setImageResource(icono);
        b.cantidad.setText(Textos.numero(cantidad));
        b.nombre.setText(nombre);
        Long antes = quedabaAntes.put(clave, cantidad);
        if (antes != null && antes != cantidad) {
            b.pila.cantidad(antes, false);
            b.pila.post(() -> b.pila.cantidad(cantidad, true));
        } else {
            b.pila.cantidad(cantidad, false);
        }
        b.getRoot().setContentDescription(descripcion);
        b.getRoot().setOnClickListener(v -> SaltanBellotas.desde(b.pila));
        return b;
    }

    /** Verde con margen, naranja desde el 80 % y rojo al pasarse (el texto dice lo mismo: no solo el color). */
    private static int colorSobre(Dto.PartidaPresupuesto x) {
        if (x.gastado > x.limite) {
            return R.color.aviso;
        }
        return Presupuestos.barra(x) >= Presupuestos.AVISO_PORCENTAJE ? R.color.acento : R.color.bien;
    }

    /** Lo que dice la ardilla en un sobre casi vacío o pasado; null si va bien. Sin regañar. */
    private String avisoSobre(Dto.PartidaPresupuesto x) {
        if (x.gastado > x.limite) {
            return x.limite == 0
                    ? getString(R.string.sobre_sin_partida, Textos.monedas(this, x.gastado), x.categoria.nombre)
                    : getString(R.string.sobre_pasado, Textos.monedas(this, x.gastado - x.limite), x.categoria.nombre);
        }
        if (x.limite > 0 && Presupuestos.barra(x) >= Presupuestos.AVISO_PORCENTAJE) {
            return getString(R.string.sobre_casi_vacio, Textos.monedas(this, x.limite - x.gastado), x.categoria.nombre);
        }
        return null;
    }

    private String estado(Dto.Presupuesto p, boolean esActual) {
        String texto = getString(esActual ? R.string.presupuesto_abierto : R.string.presupuesto_futuro);
        if (esActual && !p.cuentaParaLogros) {
            texto += "\n" + getString(soloVer ? R.string.presupuesto_no_cuenta_adulto : R.string.presupuesto_no_cuenta);
        }
        return texto;
    }

    private String detalle(Dto.PartidaPresupuesto x, boolean conCuidado) {
        if (x.gastado > x.limite) {
            return x.limite == 0 ? getString(soloVer ? R.string.presupuesto_sin_partida_adulto : R.string.presupuesto_sin_partida)
                    : getString(soloVer ? R.string.presupuesto_te_pasas_adulto : R.string.presupuesto_te_pasas, Textos.monedas(this, x.gastado - x.limite));
        }
        String texto = getString(soloVer ? R.string.presupuesto_queda_adulto : R.string.presupuesto_queda, Textos.monedas(this, x.limite - x.gastado));
        if (conCuidado && Presupuestos.barra(x) >= Presupuestos.AVISO_PORCENTAJE) {
            texto += " " + getString(R.string.presupuesto_cuidado);
        }
        return texto;
    }

    /**
     * Reparto en sobres: arriba lo que tiene (su paga de la semana o, sin paga, su monedero) y lo que
     * queda para ahorrar; un sobre por categoría con − y +, y la ardilla comentando el reparto. En la
     * semana en curso los sobres solo bajan (regla del servidor contra las trampas): el + se apaga.
     */
    private void repartir(PresupuestoViewModel.Estado e, Dto.Presupuesto p, String semana, boolean esActual) {
        DialogoRepartirBinding d = DialogoRepartirBinding.inflate(getLayoutInflater());
        boolean soloBajar = esActual && p != null;
        long base = e.pagaSemanal > 0 ? e.pagaSemanal : Math.max(0, e.monedero);
        long paso = base >= 50 ? 5 : 1;
        Map<Long, Long> limites = new LinkedHashMap<>();
        Map<Long, Long> maximos = new HashMap<>();
        for (Dto.Categoria c : e.categorias) {
            Dto.PartidaPresupuesto x = p == null ? null : Presupuestos.partida(p, c.id);
            long actual = x == null ? 0 : x.limite;
            limites.put(c.id, actual);
            maximos.put(c.id, soloBajar ? actual : Long.MAX_VALUE);
        }
        d.ayuda.setText(soloBajar ? R.string.presupuesto_solo_bajar : R.string.sobres_ayuda);
        List<Runnable> pintar = new ArrayList<>();
        // La primera vez se pintan quietos; después, cada − y + mueve una bellota.
        boolean[] animar = {false};
        d.sobra.setVisibility(base > 0 ? View.VISIBLE : View.GONE);
        d.sobra.setOnClickListener(v -> SaltanBellotas.desde(v));
        Runnable resumen = () -> {
            long repartido = 0;
            for (long l : limites.values()) {
                repartido += l;
            }
            String en = Textos.monedas(this, repartido);
            d.sobra.cantidad(Math.max(0, base - repartido), animar[0]);
            d.sobra.setContentDescription(getString(R.string.reparto_paga,
                    Textos.monedas(this, Math.max(0, base - repartido))));
            d.cuentas.setText(e.pagaSemanal > 0
                    ? getString(R.string.sobres_cuentas_paga, Textos.monedas(this, base), en,
                    Textos.monedas(this, Math.max(0, base - repartido)))
                    : base > 0 ? getString(R.string.sobres_cuentas_monedero, Textos.monedas(this, base), en,
                    Textos.monedas(this, Math.max(0, base - repartido)))
                    : getString(R.string.sobres_cuentas_sin_base, en));
            d.consejo.setText(textoConsejo(Presupuestos.consejo(base, limites, e.pasada)));
        };
        for (Dto.Categoria c : e.categorias) {
            FilaApartadoBinding f = FilaApartadoBinding.inflate(getLayoutInflater(), d.apartados, true);
            f.icono.setImageResource(Iconos.categoria(c.icono));
            f.nombre.setText(c.nombre);
            f.menos.setContentDescription(getString(R.string.sobres_menos, c.nombre));
            f.mas.setContentDescription(getString(R.string.sobres_mas, c.nombre));
            Runnable fila = () -> {
                long v = limites.get(c.id);
                f.cantidad.setText(String.valueOf(v));
                f.pila.cantidad(v, animar[0]);
                f.cantidad.setContentDescription(getString(R.string.sobres_cantidad, c.nombre, Textos.monedas(this, v)));
                f.menos.setEnabled(v > 0);
                f.mas.setEnabled(v < maximos.get(c.id));
            };
            f.menos.setOnClickListener(v -> {
                limites.put(c.id, Math.max(0, limites.get(c.id) - paso));
                fila.run();
                resumen.run();
            });
            f.mas.setOnClickListener(v -> {
                limites.put(c.id, Math.min(maximos.get(c.id), limites.get(c.id) + paso));
                fila.run();
                resumen.run();
            });
            pintar.add(fila);
        }
        for (Runnable r : pintar) {
            r.run();
        }
        resumen.run();
        animar[0] = true;
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(esActual ? R.string.esta_semana : R.string.semana_que_viene))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            List<Dto.PartidaNueva> partidas = new ArrayList<>();
            for (Map.Entry<Long, Long> x : limites.entrySet()) {
                if (x.getValue() > 0) {
                    partidas.add(new Dto.PartidaNueva(x.getKey(), x.getValue()));
                }
            }
            if (partidas.isEmpty()) {
                Toast.makeText(this, R.string.presupuesto_vacio, Toast.LENGTH_LONG).show();
                return false;
            }
            modelo.definir(semana, partidas);
            return true;
        });
    }

    private String textoConsejo(Presupuestos.Consejo c) {
        String cantidad = Textos.monedas(this, c.cantidad);
        return switch (c.tipo) {
            case NADA -> getString(R.string.consejo_nada);
            case MAS_DE_LO_QUE_TIENE -> getString(R.string.consejo_mas_de_lo_que_tienes, cantidad);
            case OLVIDA -> getString(R.string.consejo_olvida, c.categoria.nombre, cantidad);
            case SOBRA -> getString(R.string.consejo_sobra, cantidad);
            case JUSTO -> getString(R.string.consejo_justo);
        };
    }
}
