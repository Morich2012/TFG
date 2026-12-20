package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import retrofit2.Call;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Resumenes;

/**
 * Inicio del adulto. Primero lo que espera por él (tareas entregadas para aprobar, compras para
 * entregar y euros que debe) y debajo un resumen de cada hijo: nivel, reto, monedero y huchas.
 * Aprobar paga la recompensa en el servidor (RF-08).
 */
public class AdultoViewModel extends AndroidViewModel {

    /** Algo que el adulto tiene que hacer. Solo uno de los tres datos está puesto. */
    static final class Pendiente {
        final Dto.Asignacion tarea;
        final Dto.Compra compra;
        final Dto.PagoPendiente pago;
        final Dto.Miembro hijo;

        Pendiente(Dto.Asignacion tarea, Dto.Compra compra, Dto.PagoPendiente pago, Dto.Miembro hijo) {
            this.tarea = tarea;
            this.compra = compra;
            this.pago = pago;
            this.hijo = hijo;
        }

        String clave() {
            return tarea != null ? "t" + tarea.id : compra != null ? "c" + compra.id : "p" + pago.id;
        }
    }

    /** Tarjeta de un hijo en el inicio. */
    static final class ResumenHijo {
        final Dto.Miembro hijo;
        final long monedero;
        final long enHuchas;
        final Dto.Reto reto;

        ResumenHijo(Dto.Miembro hijo, long monedero, long enHuchas, Dto.Reto reto) {
            this.hijo = hijo;
            this.monedero = monedero;
            this.enHuchas = enHuchas;
            this.reto = reto;
        }
    }

    static final class Estado {
        final boolean cargando;
        final boolean cargado;
        final List<Pendiente> pendientes;
        final List<ResumenHijo> hijos;
        final ErrorApi error;

        Estado(boolean cargando, boolean cargado, List<Pendiente> pendientes, List<ResumenHijo> hijos, ErrorApi error) {
            this.cargando = cargando;
            this.cargado = cargado;
            this.pendientes = Collections.unmodifiableList(new ArrayList<>(pendientes));
            this.hijos = Collections.unmodifiableList(new ArrayList<>(hijos));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, cargado, pendientes, hijos, error);
        }
    }

    private final ClienteApi cliente;
    private final long familiaId;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, false, Collections.emptyList(), Collections.emptyList(), null));
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();
    /**
     * Una Idempotency-Key por asignación aprobada. Si la respuesta se pierde y el adulto vuelve a
     * pulsar, se reenvía la misma clave y el servidor no paga dos veces.
     */
    private final Map<Long, String> claves = new HashMap<>();

    public AdultoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        familiaId = tfg.almacen().sesion().familiaId;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Miembro> miembros = new ArrayList<>();
        List<Dto.Cuenta> cuentas = new ArrayList<>();
        List<Dto.Asignacion> hechas = new ArrayList<>();
        List<Dto.Compra> compras = new ArrayList<>();
        List<Dto.PagoPendiente> pagos = new ArrayList<>();
        List<Dto.Reto> retos = new ArrayList<>();
        Espera espera = new Espera(6, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
                return;
            }
            Map<Long, Dto.Miembro> porId = new HashMap<>();
            for (Dto.Miembro m : miembros) {
                porId.put(m.id, m);
            }
            List<Pendiente> pendientes = new ArrayList<>();
            for (Dto.Asignacion a : hechas) {
                pendientes.add(new Pendiente(a, null, null, hijo(porId, a.hijoId)));
            }
            for (Dto.Compra c : compras) {
                pendientes.add(new Pendiente(null, c, null, hijo(porId, c.hijoId)));
            }
            for (Dto.PagoPendiente p : pagos) {
                pendientes.add(new Pendiente(null, null, p, hijo(porId, p.hijoId)));
            }
            Map<Long, Long> monederos = Resumenes.monederos(cuentas);
            Map<Long, Long> huchas = Resumenes.enHuchas(cuentas);
            List<ResumenHijo> hijos = new ArrayList<>();
            for (Dto.Miembro m : miembros) {
                if (!m.esAdulto()) {
                    hijos.add(new ResumenHijo(m, monederos.getOrDefault(m.id, 0L), huchas.getOrDefault(m.id, 0L),
                            Resumenes.retoActual(retos, m.id)));
                }
            }
            estado.setValue(new Estado(false, true, pendientes, hijos, null));
        });

        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros::addAll));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas::addAll));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, "HECHA"), new Recoger<>(espera, hechas::addAll));
        cliente.enviar(cliente.api().listarCompras(familiaId, "PEDIDA"), new Recoger<>(espera, compras::addAll));
        cliente.enviar(cliente.api().listarPagosPendientes(familiaId), new Recoger<>(espera, pagos::addAll));
        cliente.enviar(cliente.api().listarRetos(familiaId, null), new Recoger<>(espera, retos::addAll));
    }

    /** Un hijo que ya no está en la lista (dado de baja) se pinta con su id y el primer avatar. */
    private static Dto.Miembro hijo(Map<Long, Dto.Miembro> porId, long id) {
        Dto.Miembro m = porId.get(id);
        if (m == null) {
            m = new Dto.Miembro();
            m.id = id;
            m.nombre = "#" + id;
        }
        return m;
    }

    void aprobar(Dto.Asignacion a) {
        accion(cliente.api().revisarTarea(familiaId, a.id, claves.computeIfAbsent(a.id, id -> UUID.randomUUID().toString()),
                new Dto.Revision("APROBADA", null)), () -> claves.remove(a.id));
    }

    void devolver(Dto.Asignacion a, String motivo) {
        accion(cliente.api().revisarTarea(familiaId, a.id, UUID.randomUUID().toString(),
                new Dto.Revision("RECHAZADA", motivo)), null);
    }

    void entregar(Dto.Compra c) {
        accion(cliente.api().entregarCompra(familiaId, c.id), null);
    }

    void marcarPagado(Dto.PagoPendiente p) {
        accion(cliente.api().marcarPagado(familiaId, p.id), null);
    }

    private <T> void accion(Call<T> llamada, Runnable alAcabar) {
        estado.setValue(estado.getValue().conCarga(true, null));
        cliente.enviar(llamada, new ClienteApi.Resultado<T>() {
            @Override
            public void ok(T valor) {
                if (alAcabar != null) {
                    alAcabar.run();
                }
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargar();
            }
        });
    }

    /** Da de alta a un hijo; el servidor le crea su monedero, que aparece al recargar. */
    void altaHijo(String nombre, Integer anio, String avatar) {
        accion(cliente.api().altaHijo(familiaId, new Dto.AltaHijo(nombre, avatar, anio, true)), null);
    }

    /** Guarda el resultado de una de las llamadas de {@link #cargar} y avisa a la espera. */
    private static final class Recoger<T> implements ClienteApi.Resultado<T> {
        private final Espera espera;
        private final java.util.function.Consumer<T> guardar;

        Recoger(Espera espera, java.util.function.Consumer<T> guardar) {
            this.espera = espera;
            this.guardar = guardar;
        }

        @Override
        public void ok(T valor) {
            guardar.accept(valor);
            espera.ok();
        }

        @Override
        public void error(ErrorApi e) {
            espera.error(e);
        }
    }
}
