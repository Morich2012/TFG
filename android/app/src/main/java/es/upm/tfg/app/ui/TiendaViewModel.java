package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Tienda del hijo (RF-15, RF-36): su saldo, las recompensas, sus compras y el canje por euros.
 * Guarda también sus huchas, para que la tienda le recuerde cuánto le alejaría cada compra de su
 * meta (coste de oportunidad, CU-16).
 */
public class TiendaViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final long saldo;
        final int monedasPorEuro;
        final List<Dto.Recompensa> recompensas;
        final List<Dto.Compra> compras;
        final List<Dto.Cuenta> huchas;
        /** null si la familia no tiene inflación. */
        final Dto.ReglaInflacion inflacion;
        /** El de esta semana, o null. */
        final Dto.Presupuesto presupuesto;
        final ErrorApi error;

        Estado(boolean cargando, long saldo, int monedasPorEuro, List<Dto.Recompensa> recompensas,
                List<Dto.Compra> compras, List<Dto.Cuenta> huchas, Dto.ReglaInflacion inflacion, Dto.Presupuesto presupuesto,
                ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.monedasPorEuro = monedasPorEuro;
            this.recompensas = Collections.unmodifiableList(new ArrayList<>(recompensas));
            this.compras = Collections.unmodifiableList(new ArrayList<>(compras));
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.inflacion = inflacion;
            this.presupuesto = presupuesto;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, monedasPorEuro, recompensas, compras, huchas, inflacion, presupuesto,
                    error);
        }

        /** La hucha a la que menos le falta para su meta, o null. */
        Dto.Cuenta huchaMasCercana() {
            Dto.Cuenta mejor = null;
            for (Dto.Cuenta h : huchas) {
                if (h.meta != null && h.saldo < h.meta && (mejor == null || h.meta - h.saldo < mejor.meta - mejor.saldo)) {
                    mejor = h;
                }
            }
            return mejor;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, 0, 10,
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null, null, null));

    public TiendaViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        long[] saldo = {0};
        int[] cambio = {10};
        List<Dto.Recompensa> recompensas = new ArrayList<>();
        List<Dto.Compra> compras = new ArrayList<>();
        List<Dto.Cuenta> huchas = new ArrayList<>();
        Dto.ReglaInflacion[] inflacion = {null};
        Dto.Presupuesto[] presupuesto = {null};
        Espera espera = new Espera(6, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, saldo[0], cambio[0], recompensas, compras, huchas, inflacion[0],
                        presupuesto[0], null));
            }
        });
        cliente.enviar(cliente.api().obtenerInflacion(familiaId), new RecogerOpcional<>(espera, r -> inflacion[0] = r));
        cliente.enviar(cliente.api().obtenerPresupuesto(familiaId, miembroId, "actual"),
                new RecogerOpcional<>(espera, p -> presupuesto[0] = p));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    huchas.add(c);
                }
            }
        }));
        cliente.enviar(cliente.api().listarRecompensas(familiaId), new Recoger<>(espera, recompensas::addAll));
        cliente.enviar(cliente.api().listarCompras(familiaId, null), new Recoger<>(espera, compras::addAll));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> cambio[0] = f.monedasPorEuro));
    }

    /** Compra al precio que el hijo ha visto; si ha cambiado, el servidor responde PRECIO_CAMBIADO. */
    void comprar(Dto.Recompensa r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "comprar " + r.id + " a " + r.precio;
        accion(cliente.api().comprarRecompensa(familiaId, clave(operacion), new Dto.NuevaCompra(r.id, r.precio)),
                operacion, compra -> mostrarMensaje(compra.mensajeCosteOportunidad));
    }

    void canjear(long monedas) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "canjear " + monedas;
        accion(cliente.api().canjearEuros(familiaId, clave(operacion), new Dto.Cantidad(monedas)), operacion, null);
    }
}
