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
import es.upm.tfg.app.databinding.ItemMontonPeriodoBinding;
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
            vista.tituloGasta.setText(R.string.en_que_se_va_adulto);
        } else {
            // El hijo ve montones de bellotas en vez de la gráfica de barras.
            vista.leyenda.setVisibility(View.GONE);
            vista.grafica.setVisibility(View.GONE);
            vista.montonesExplicacion.setVisibility(View.VISIBLE);
            vista.montonesDesliza.setVisibility(View.VISIBLE);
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
            if (!adulto) {
                pintarMontones();
            }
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

    /**
     * Un montón por periodo con lo que tenía entre monedero y huchas, el último («Esta semana») a la
     * derecha y elegido. Al tocar uno, debajo se dice cuánto había en el monedero y en las huchas.
     */
    private void pintarMontones() {
        vista.montonesExplicacion.setText("DIA".equals(datos.agrupacion) ? R.string.montones_explicacion_dia
                : "MES".equals(datos.agrupacion) ? R.string.montones_explicacion_mes : R.string.montones_explicacion);
        vista.montones.removeAllViews();
        int ultimo = datos.serieSaldo.size() - 1;
        for (int i = 0; i <= ultimo; i++) {
            Dto.PuntoSaldo p = datos.serieSaldo.get(i);
            long total = p.monedero + p.huchas;
            ItemMontonPeriodoBinding b = ItemMontonPeriodoBinding.inflate(getLayoutInflater(), vista.montones, false);
            b.monton.setImageResource(Monton.dibujo(Monton.etapa(total)));
            b.cuantas.setText(Textos.numero(total));
            String cuando = i == ultimo ? getString("DIA".equals(datos.agrupacion) ? R.string.periodo_hoy
                    : "MES".equals(datos.agrupacion) ? R.string.periodo_este_mes : R.string.periodo_esta_semana)
                    : etiqueta(p.periodo);
            b.cuando.setText(cuando);
            b.getRoot().setContentDescription(getString(R.string.monton_periodo_descripcion, cuando,
                    Textos.monedas(this, total)));
            b.getRoot().setSelected(i == ultimo);
            int indice = i;
            b.getRoot().setOnClickListener(v -> {
                SaltanBellotas.desde(b.monton);
                for (int j = 0; j < vista.montones.getChildCount(); j++) {
                    vista.montones.getChildAt(j).setSelected(j == indice);
                }
                describirPeriodo(indice);
            });
            vista.montones.addView(b.getRoot());
        }
        vista.montonesDesliza.post(() -> vista.montonesDesliza.fullScroll(View.FOCUS_RIGHT));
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

    /** «8 de cada 10»: los niños entienden mejor una parte de 10 que un porcentaje. */
    private static int deCada10(long parte, long total) {
        return total <= 0 ? 0 : (int) Math.round(parte * 10.0 / total);
    }

    private List<Tarjeta> tarjetasResumen() {
        List<Tarjeta> t = new ArrayList<>();
        int tasa = (int) Math.round(datos.tasaAhorro * 100);
        int diez = (int) Math.round(datos.tasaAhorro * 10);
        if (adulto) {
            t.add(Tarjeta.de("tasa", getString(R.string.tasa_ahorro))
                    .cifra(getString(R.string.porcentaje, tasa))
                    .detalle(getString(R.string.tasa_ahorro_explicacion_adulto, diez))
                    .progreso(tasa)
                    .iconoTenido(R.drawable.ic_nav_huchas, R.color.bien)
                    .crear());
            t.add(Tarjeta.de("interes", getString(R.string.interes_generado))
                    .cifra(Textos.monedas(this, datos.interesGenerado))
                    .detalle(getString(R.string.interes_generado_explicacion_adulto))
                    .icono(R.drawable.ic_bellota)
                    .crear());
            return t;
        }
        t.add(Tarjeta.de("tasa", getString(R.string.ahorro_titulo_hijo))
                .cifra(getString(R.string.de_cada_10, diez))
                .detalle(getString(diez >= 5 ? R.string.ahorro_bien : R.string.ahorro_mas, diez))
                .progreso(tasa, R.color.bien)
                .iconoTenido(R.drawable.ic_nav_huchas, R.color.bien)
                .crear());
        t.add(Tarjeta.de("interes", getString(R.string.interes_titulo_hijo))
                .cifra(Textos.monedas(this, datos.interesGenerado))
                .detalle(getString(R.string.interes_generado_explicacion))
                .icono(R.drawable.ic_bellota)
                .crear());
        return t;
    }

    private String parte(long valor, long total, boolean ganado) {
        int d = deCada10(valor, total);
        if (d == 0) {
            return getString(ganado ? R.string.parte_ganado_poco : R.string.parte_gastado_poco);
        }
        return getString(ganado ? R.string.parte_ganado : R.string.parte_gastado, d);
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
                    .detalle(adulto ? null : parte(e.getValue(), total, true))
                    .progreso((int) (e.getValue() * 100 / Math.max(1, total)), R.color.bien)
                    .iconoTenido(iconoIngreso(e.getKey()), R.color.bien)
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
            Tarjeta.Builder b;
            if (g.categoria != null) {
                b = Tarjeta.de("gasto-" + g.categoria.id, g.categoria.nombre).icono(Iconos.categoria(g.categoria.icono));
            } else {
                b = Tarjeta.de("gasto-" + g.origen, nombreOrigen(g.origen))
                        .iconoTenido(iconoOrigen(g.origen), R.color.acento);
            }
            t.add(b.cifra(Textos.monedas(this, g.total))
                    .detalle(adulto ? null : parte(g.total, total, false))
                    .progreso((int) (g.total * 100 / Math.max(1, total)), R.color.acento)
                    .crear());
        }
        return t;
    }

    private static int iconoIngreso(String tipo) {
        switch (tipo) {
            case "RECOMPENSA_TAREA": return R.drawable.ic_nav_tareas;
            case "PAGA": return R.drawable.ic_presupuesto;
            case "INTERES": return R.drawable.ic_nav_huchas;
            case "BONIFICACION_BLOQUEO": return R.drawable.ic_candado;
            case "TRANSFERENCIA": return R.drawable.ic_enviar;
            case "RECOMPENSA_RETO": return R.drawable.ic_reto;
            case "AJUSTE_MANUAL": return R.drawable.ic_nav_familia;
            case "SERVICIO": return R.drawable.ic_servicios;
            case "ADELANTO_PAGA": return R.drawable.ic_adelanto;
            default: return R.drawable.ic_mas;
        }
    }

    /** Lo que sale sin categoría se nombra por su origen: nunca «sin categoría». */
    private String nombreOrigen(String origen) {
        if (origen == null) {
            return getString(R.string.gasto_origen_otros);
        }
        switch (origen) {
            case "COMPRA": return getString(R.string.gasto_origen_compra);
            case "TRANSFERENCIA": return getString(R.string.gasto_origen_transferencia);
            case "DONACION": return getString(R.string.gasto_origen_donacion);
            case "IMPUESTO": return getString(R.string.gasto_origen_impuesto);
            case "GASTO_COMUN": return getString(R.string.gasto_origen_gasto_comun);
            case "PRESTAMO": return getString(R.string.gasto_origen_prestamo);
            case "DEVOLUCION_PRESTAMO": return getString(R.string.gasto_origen_devolucion_prestamo);
            case "AJUSTE_MANUAL": return getString(adulto ? R.string.gasto_origen_ajuste_adulto : R.string.gasto_origen_ajuste);
            case "CANJE_EUROS": return getString(R.string.gasto_origen_canje);
            case "SERVICIO": return getString(R.string.gasto_origen_servicio);
            case "ADELANTO_PAGA": return getString(R.string.gasto_origen_adelanto);
            case "AHORRO":
            case "RETIRADA_HUCHA": return getString(R.string.gasto_origen_huchas);
            case "RECOMPENSA_TAREA":
            case "RECOMPENSA_RETO":
            case "PAGA":
            case "INTERES":
            case "BONIFICACION_BLOQUEO": return getString(R.string.gasto_origen_devuelto);
            default: return getString(R.string.gasto_origen_otros);
        }
    }

    private static int iconoOrigen(String origen) {
        if (origen == null) {
            return R.drawable.ic_mas;
        }
        switch (origen) {
            case "COMPRA": return R.drawable.ic_nav_tienda;
            case "TRANSFERENCIA": return R.drawable.ic_enviar;
            case "DONACION": return R.drawable.ic_corazon;
            case "IMPUESTO":
            case "GASTO_COMUN": return R.drawable.ic_bote;
            case "PRESTAMO":
            case "DEVOLUCION_PRESTAMO": return R.drawable.ic_prestamo;
            case "AJUSTE_MANUAL": return R.drawable.ic_nav_familia;
            case "CANJE_EUROS": return R.drawable.ic_canje;
            case "SERVICIO": return R.drawable.ic_servicios;
            case "ADELANTO_PAGA": return R.drawable.ic_adelanto;
            case "AHORRO":
            case "RETIRADA_HUCHA": return R.drawable.ic_nav_huchas;
            default: return R.drawable.ic_mas;
        }
    }
}
