package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityEstadisticasBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * Los números de un hijo (RF-26): cómo ha cambiado lo que tiene en el monedero y en las huchas,
 * qué parte de lo que gana no gasta (tasa de ahorro), cuánto le ha dado el interés, de dónde
 * viene su dinero y en qué se le va. La gráfica tiene al lado sus cifras en texto.
 */
public class EstadisticasActivity extends AppCompatActivity {

    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";

    private static final Locale ES = Locale.forLanguageTag("es-ES");

    private ActivityEstadisticasBinding vista;
    private boolean adulto;
    private EstadisticasViewModel modelo;
    private Dto.Estadisticas datos;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityEstadisticasBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        // Un adulto mirando los números de un hijo: textos en tercera persona («ha ganado», no «has ganado»).
        adulto = !"HIJO".equals(Navegacion.app(this).almacen().sesion().rol);
        if (adulto) {
            vista.tituloTienes.setText(R.string.lo_que_tiene);
            vista.tituloViene.setText(R.string.de_donde_viene_adulto);
        }
        String nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        setTitle(nombre == null ? getString(R.string.titulo_numeros) : getString(R.string.numeros_de, nombre));

        modelo = new ViewModelProvider(this).get(EstadisticasViewModel.class);
        if (getIntent().hasExtra(EXTRA_HIJO)) {
            modelo.hijo(getIntent().getLongExtra(EXTRA_HIJO, -1));
        }
        vista.agrupacion.check(boton(modelo.agrupacion()));
        vista.agrupacion.addOnButtonCheckedListener((g, id, marcado) -> {
            if (marcado) {
                modelo.agrupar(id == R.id.por_dia ? "DIA" : id == R.id.por_mes ? "MES" : "SEMANA");
            }
        });
        AdaptadorTarjetas resumen = lista(vista.resumen);
        AdaptadorTarjetas ingresos = lista(vista.ingresos);
        AdaptadorTarjetas gastos = lista(vista.gastos);
        vista.grafica.alElegir(this::describirPeriodo);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            datos = e.datos;
            if (datos == null) {
                return;
            }
            List<String> etiquetas = new ArrayList<>();
            for (Dto.PuntoSaldo p : datos.serieSaldo) {
                etiquetas.add(etiqueta(p.periodo));
            }
            vista.grafica.mostrar(datos.serieSaldo, etiquetas);
            vista.grafica.setContentDescription(descripcionGrafica());
            describirPeriodo(datos.serieSaldo.size() - 1);
            resumen.submitList(tarjetasResumen());
            ingresos.submitList(tarjetasIngresos());
            gastos.submitList(tarjetasGastos());
            vista.sinIngresos.setVisibility(datos.ingresosPorTipo.isEmpty() ? View.VISIBLE : View.GONE);
            vista.sinGastos.setVisibility(datos.gastosPorCategoria.isEmpty() ? View.VISIBLE : View.GONE);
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

    private static int boton(String agrupacion) {
        return "DIA".equals(agrupacion) ? R.id.por_dia : "MES".equals(agrupacion) ? R.id.por_mes : R.id.por_semana;
    }

    private AdaptadorTarjetas lista(RecyclerView r) {
        AdaptadorTarjetas a = new AdaptadorTarjetas();
        r.setLayoutManager(new LinearLayoutManager(this));
        r.setAdapter(a);
        return a;
    }

    private String etiqueta(String periodo) {
        LocalDate d = LocalDate.parse(periodo);
        return "MES".equals(datos.agrupacion) ? DateTimeFormatter.ofPattern("MMM yy", ES).format(d)
                : DateTimeFormatter.ofPattern("d/M", ES).format(d);
    }

    /** Las cifras de la barra elegida, en texto: la gráfica nunca depende solo del color. */
    private void describirPeriodo(int i) {
        if (datos == null || i < 0 || i >= datos.serieSaldo.size()) {
            vista.periodo.setText(null);
            return;
        }
        Dto.PuntoSaldo p = datos.serieSaldo.get(i);
        int titulo = "DIA".equals(datos.agrupacion) ? R.string.periodo_dia
                : "MES".equals(datos.agrupacion) ? R.string.periodo_mes : R.string.periodo_semana;
        vista.periodo.setText(getString(R.string.periodo_saldo, getString(titulo, etiqueta(p.periodo)),
                Textos.monedas(this, p.monedero), Textos.monedas(this, p.huchas)));
    }

    private String descripcionGrafica() {
        if (datos.serieSaldo.isEmpty()) {
            return null;
        }
        Dto.PuntoSaldo primero = datos.serieSaldo.get(0);
        Dto.PuntoSaldo ultimo = datos.serieSaldo.get(datos.serieSaldo.size() - 1);
        return getString(adulto ? R.string.grafica_descripcion_adulto : R.string.grafica_descripcion, Textos.monedas(this, primero.monedero + primero.huchas),
                Textos.monedas(this, ultimo.monedero + ultimo.huchas));
    }

    private List<Tarjeta> tarjetasResumen() {
        List<Tarjeta> t = new ArrayList<>();
        int tasa = (int) Math.round(datos.tasaAhorro * 100);
        t.add(Tarjeta.de("tasa", getString(R.string.tasa_ahorro))
                .cifra(getString(R.string.porcentaje, tasa))
                .detalle(getString(adulto ? R.string.tasa_ahorro_explicacion_adulto : R.string.tasa_ahorro_explicacion, Math.round(datos.tasaAhorro * 10)))
                .progreso(tasa)
                .crear());
        t.add(Tarjeta.de("interes", getString(R.string.interes_generado))
                .cifra(Textos.monedas(this, datos.interesGenerado))
                .detalle(getString(adulto ? R.string.interes_generado_explicacion_adulto : R.string.interes_generado_explicacion))
                .crear());
        return t;
    }

    private List<Tarjeta> tarjetasIngresos() {
        long total = 0;
        for (long v : datos.ingresosPorTipo.values()) {
            total += v;
        }
        List<Tarjeta> t = new ArrayList<>();
        for (Map.Entry<String, Long> e : datos.ingresosPorTipo.entrySet()) {
            t.add(Tarjeta.de("ingreso-" + e.getKey(), Textos.tipoIngreso(this, e.getKey(), adulto))
                    .cifra(Textos.monedas(this, e.getValue()))
                    .progreso((int) (e.getValue() * 100 / Math.max(1, total)))
                    .crear());
        }
        return t;
    }

    private List<Tarjeta> tarjetasGastos() {
        long total = 0;
        for (Dto.GastoCategoria g : datos.gastosPorCategoria) {
            total += g.total;
        }
        List<Tarjeta> t = new ArrayList<>();
        for (Dto.GastoCategoria g : datos.gastosPorCategoria) {
            String nombre = g.categoria == null ? getString(R.string.sin_categoria) : g.categoria.nombre;
            t.add(Tarjeta.de("gasto-" + nombre, nombre)
                    .cifra(Textos.monedas(this, g.total))
                    .progreso((int) (g.total * 100 / Math.max(1, total)))
                    .crear());
        }
        return t;
    }
}
