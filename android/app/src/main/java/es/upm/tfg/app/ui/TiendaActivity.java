package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Presupuestos;
import es.upm.tfg.app.databinding.ActivityTiendaBinding;

/**
 * Tienda del hijo. Cada recompensa enseña lo que cuesta, cuánto le quedaría o le faltaría y qué
 * parte de su hucha más cercana a la meta supone (coste de oportunidad). Antes de comprar se le
 * pregunta si lo necesita o solo le apetece, y después se le muestra el mensaje del servidor.
 */
public class TiendaActivity extends AppCompatActivity {

    private ActivityTiendaBinding vista;
    private TiendaViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTiendaBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);

        modelo = new ViewModelProvider(this).get(TiendaViewModel.class);
        AdaptadorTarjetas recompensas = new AdaptadorTarjetas();
        AdaptadorTarjetas compras = new AdaptadorTarjetas();
        vista.recompensas.setLayoutManager(new LinearLayoutManager(this));
        vista.recompensas.setAdapter(recompensas);
        vista.compras.setLayoutManager(new LinearLayoutManager(this));
        vista.compras.setAdapter(compras);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.canjear.setOnClickListener(v -> pedirCanje(modelo.estado().getValue()));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.saldo.setText(Textos.monedas(this, e.saldo));
            long centimos = Finanzas.centimos(e.saldo, e.monedasPorEuro);
            vista.saldoEuros.setText(centimos >= 0 ? getString(R.string.equivale_a, Finanzas.euros(centimos)) : null);
            recompensas.submitList(tarjetasRecompensas(e));
            compras.submitList(tarjetasCompras(e));
            boolean listo = !e.cargando && e.error == null;
            vista.sinRecompensas.setVisibility(listo && e.recompensas.isEmpty() ? View.VISIBLE : View.GONE);
            vista.sinCompras.setVisibility(listo && e.compras.isEmpty() ? View.VISIBLE : View.GONE);
            boolean inflacion = e.inflacion != null && Boolean.TRUE.equals(e.inflacion.activa);
            vista.inflacion.setVisibility(inflacion ? View.VISIBLE : View.GONE);
            if (inflacion) {
                vista.inflacion.setText(getString(R.string.inflacion_hijo, Finanzas.tipo(e.inflacion.tipoMensualPb),
                        Finanzas.precioTrasInflacion(100, e.inflacion.tipoMensualPb, 12),
                        e.inflacion.proximaSubida == null ? "—" : Textos.dia(e.inflacion.proximaSubida)));
            }
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        modelo.mensaje().observe(this, m -> {
            String texto = m.tomar();
            if (texto != null) {
                Dialogos.informar(this, getString(R.string.piensa), texto);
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);
        modelo.cargar();
    }

    private List<Tarjeta> tarjetasRecompensas(TiendaViewModel.Estado e) {
        Dto.Cuenta hucha = e.huchaMasCercana();
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Recompensa r : e.recompensas) {
            boolean agotada = r.existencias != null && r.existencias == 0;
            boolean llega = e.saldo >= r.precio;
            StringBuilder detalle = new StringBuilder(llega
                    ? getString(R.string.te_quedarian, Textos.monedas(this, e.saldo - r.precio))
                    : getString(R.string.te_faltan, Textos.monedas(this, r.precio - e.saldo)));
            if (hucha != null) {
                detalle.append('\n').append(getString(R.string.parte_de_hucha,
                        Finanzas.porcentaje(r.precio, hucha.meta), hucha.nombre));
            }
            if (r.existencias != null) {
                detalle.append('\n').append(agotada ? getString(R.string.agotada) : getString(R.string.quedan, r.existencias));
            }
            lista.add(Tarjeta.de("r" + r.id, r.nombre)
                    .cifra(Textos.monedas(this, r.precio))
                    .detalle(detalle.toString())
                    .principal(getString(R.string.comprar), () -> confirmarCompra(r, e.saldo, e.presupuesto), llega && !agotada)
                    .crear());
        }
        return lista;
    }

    private List<Tarjeta> tarjetasCompras(TiendaViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Compra c : e.compras) {
            int estado = "ENTREGADA".equals(c.estado) ? R.string.compra_entregada
                    : "CANCELADA".equals(c.estado) ? R.string.compra_cancelada : R.string.compra_pedida;
            lista.add(Tarjeta.de("c" + c.id, c.nombreRecompensa)
                    .cifra("−" + c.precioPagado)
                    .detalle(getString(estado))
                    .crear());
        }
        return lista;
    }

    /** Cómo quedaría su partida del presupuesto con la compra, o null si no hay nada que decir. */
    private String avisoPresupuesto(Dto.Recompensa r, Dto.Presupuesto p) {
        if (r.categoria == null) {
            return null;
        }
        Presupuestos.Aviso aviso = Presupuestos.alComprar(p, r.categoria.id, r.precio);
        if (aviso == Presupuestos.Aviso.SIN_PARTIDA) {
            return getString(R.string.presupuesto_aviso_sin_partida, r.categoria.nombre);
        }
        if (aviso == Presupuestos.Aviso.NINGUNO) {
            return null;
        }
        Dto.PartidaPresupuesto x = Presupuestos.partida(p, r.categoria.id);
        return getString(aviso == Presupuestos.Aviso.SE_PASA ? R.string.presupuesto_aviso_se_pasa
                        : R.string.presupuesto_aviso_queda_poco, r.categoria.nombre,
                Textos.monedas(this, x.gastado + r.precio), Textos.monedas(this, x.limite));
    }

    /**
     * La pausa antes de pagar: ¿lo necesito o solo me apetece? (compra impulsiva). Dice con qué se
     * queda y, si tiene presupuesto, cómo queda su partida (RF-21).
     */
    private void confirmarCompra(Dto.Recompensa r, long saldo, Dto.Presupuesto presupuesto) {
        String mensaje = getString(R.string.comprar_mensaje, Textos.monedas(this, saldo - r.precio));
        String aviso = avisoPresupuesto(r, presupuesto);
        if (aviso != null) {
            mensaje += "\n\n" + aviso;
        }
        Dialogos.confirmar(this, getString(R.string.comprar_titulo, r.nombre, Textos.monedas(this, r.precio)),
                mensaje,
                getString(R.string.comprar), () -> modelo.comprar(r));
    }

    private void pedirCanje(TiendaViewModel.Estado e) {
        int mpe = e.monedasPorEuro;
        Dialogos.pedirCantidad(this, getString(R.string.canjear_euros),
                getString(R.string.canjear_explicacion, Textos.monedas(this, mpe)),
                n -> {
                    long c = Finanzas.centimos(n, mpe);
                    return c >= 0 ? getString(R.string.equivale_a, Finanzas.euros(c)) : getString(R.string.no_exacto);
                },
                getString(R.string.canjear), modelo::canjear, null, null);
    }
}
