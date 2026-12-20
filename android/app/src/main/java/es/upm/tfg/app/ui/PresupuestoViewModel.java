package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Presupuestos;

/**
 * Presupuesto de un hijo (RF-21): el de la semana pasada (su resultado), el de esta y el de la
 * siguiente, y las categorías para repartir. Los padres lo ven; solo el hijo lo hace.
 */
public class PresupuestoViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        /** Cada uno es null si no hay presupuesto esa semana. */
        final Dto.Presupuesto pasada;
        final Dto.Presupuesto actual;
        final Dto.Presupuesto siguiente;
        final List<Dto.Categoria> categorias;
        /** Lo que puede repartir cada semana de su paga (0 sin paga). */
        final long pagaSemanal;
        /** Su monedero; -1 si no se sabe (los padres no lo cargan aquí). */
        final long monedero;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Presupuesto pasada, Dto.Presupuesto actual, Dto.Presupuesto siguiente,
                List<Dto.Categoria> categorias, long pagaSemanal, long monedero, ErrorApi error) {
            this.pagaSemanal = pagaSemanal;
            this.monedero = monedero;
            this.cargando = cargando;
            this.pasada = pasada;
            this.actual = actual;
            this.siguiente = siguiente;
            this.categorias = Collections.unmodifiableList(new ArrayList<>(categorias));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, pasada, actual, siguiente, categorias, pagaSemanal, monedero, error);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, null, null, null, Collections.emptyList(), 0, -1, null));
    private long hijoId;

    public PresupuestoViewModel(@NonNull Application app) {
        super(app);
        hijoId = miembroId;
    }

    void hijo(long id) {
        hijoId = id;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    /** El lunes de la semana que viene, para pedir o guardar su presupuesto. */
    static String semanaSiguiente() {
        return Presupuestos.lunes(LocalDate.now()).plusWeeks(1).toString();
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Dto.Presupuesto[] semanas = new Dto.Presupuesto[3];
        List<Dto.Categoria> categorias = new ArrayList<>();
        Dto.ReglaPaga[] paga = {null};
        long[] monedero = {-1};
        boolean esElHijo = hijoId == miembroId;
        Espera espera = new Espera(esElHijo ? 6 : 5, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, semanas[0], semanas[1], semanas[2], categorias,
                        Presupuestos.pagaSemanal(paga[0]), monedero[0], null));
            }
        });
        cliente.enviar(cliente.api().obtenerPaga(familiaId, hijoId), new RecogerOpcional<>(espera, p -> paga[0] = p));
        if (esElHijo) {
            cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
                for (Dto.Cuenta c : cuentas) {
                    if ("MONEDERO".equals(c.tipo)) {
                        monedero[0] = c.saldo;
                    }
                }
            }));
        }
        String pasada = Presupuestos.lunes(LocalDate.now()).minusWeeks(1).toString();
        cliente.enviar(cliente.api().obtenerPresupuesto(familiaId, hijoId, pasada),
                new RecogerOpcional<>(espera, p -> semanas[0] = p));
        cliente.enviar(cliente.api().obtenerPresupuesto(familiaId, hijoId, "actual"),
                new RecogerOpcional<>(espera, p -> semanas[1] = p));
        cliente.enviar(cliente.api().obtenerPresupuesto(familiaId, hijoId, semanaSiguiente()),
                new RecogerOpcional<>(espera, p -> semanas[2] = p));
        cliente.enviar(cliente.api().listarCategorias(familiaId), new Recoger<>(espera, categorias::addAll));
    }

    /** semana: "actual" o el lunes de la siguiente. */
    void definir(String semana, List<Dto.PartidaNueva> partidas) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().definirPresupuesto(familiaId, hijoId, semana, new Dto.DefinirPresupuesto(partidas)),
                null);
    }
}
