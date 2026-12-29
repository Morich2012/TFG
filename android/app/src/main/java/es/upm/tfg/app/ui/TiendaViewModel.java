package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Packs;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.CosteCompra;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Precios;
import es.upm.tfg.app.datos.Ritmos;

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
        /** La tarea que más le han aprobado, para dar los precios en tareas; null si no hay. */
        final CosteCompra.Tarea tarea;
        /** Las tareas distintas que tiene o ha hecho, para dar cada premio en una tarea distinta. */
        final List<CosteCompra.Tarea> tareas;
        /** Monedas por semana que mete en su hucha más cercana (0 si no se sabe). */
        final double ritmo;
        /** Lista de deseos que esperan, por id de recompensa, y si tiene la mecánica LISTA_DESEOS. */
        final Map<Long, Dto.Deseo> deseos;
        final boolean puedeDesear;
        /** Sus suscripciones vivas, por id de recompensa, y si tiene la mecánica SUSCRIPCIONES. */
        final Map<Long, Dto.Suscripcion> suscripciones;
        final boolean puedeSuscribir;
        /** La comparación de precios del día, o null si no tiene la mecánica COMPARAR_PRECIOS. */
        final Dto.Comparacion comparacion;
        final ErrorApi error;

        Estado(boolean cargando, long saldo, int monedasPorEuro, List<Dto.Recompensa> recompensas,
                List<Dto.Compra> compras, List<Dto.Cuenta> huchas, Dto.ReglaInflacion inflacion, Dto.Presupuesto presupuesto,
                CosteCompra.Tarea tarea, List<CosteCompra.Tarea> tareas, double ritmo, Map<Long, Dto.Deseo> deseos, boolean puedeDesear,
                Map<Long, Dto.Suscripcion> suscripciones, boolean puedeSuscribir, Dto.Comparacion comparacion,
                ErrorApi error) {
            this.comparacion = comparacion;
            this.suscripciones = Collections.unmodifiableMap(new HashMap<>(suscripciones));
            this.puedeSuscribir = puedeSuscribir;
            this.deseos = Collections.unmodifiableMap(new HashMap<>(deseos));
            this.puedeDesear = puedeDesear;
            this.tarea = tarea;
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.ritmo = ritmo;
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
                    tarea, tareas, ritmo, deseos, puedeDesear, suscripciones, puedeSuscribir, comparacion, error);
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
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null, null, null,
            Collections.emptyList(), 0,
            Collections.emptyMap(), false, Collections.emptyMap(), false, null, null));

    public TiendaViewModel(@NonNull Application app) {
        super(app);
        estado.setValue(recordado(estado.getValue()));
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
        Dto.ReglaPaga[] paga = {null};
        List<Dto.Asignacion> aprobadas = new ArrayList<>();
        List<Dto.Asignacion> actuales = new ArrayList<>();
        List<CosteCompra.Tarea> tareas = new ArrayList<>();
        List<Dto.Movimiento> movimientos = new ArrayList<>();
        Map<Long, Dto.Deseo> deseos = new HashMap<>();
        boolean[] puedeDesear = {false};
        Map<Long, Dto.Suscripcion> suscripciones = new HashMap<>();
        boolean[] puedeSuscribir = {false};
        Dto.Comparacion[] comparacion = {null};
        Espera espera = new Espera(13, error -> {
            List<Dto.Asignacion> todas = new ArrayList<>(aprobadas);
            todas.addAll(actuales);
            tareas.addAll(CosteCompra.tareasDistintas(todas));
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                Estado e = new Estado(false, saldo[0], cambio[0], recompensas, compras, huchas, inflacion[0],
                        presupuesto[0], CosteCompra.tareaHabitual(aprobadas), tareas, 0, deseos, puedeDesear[0], suscripciones,
                        puedeSuscribir[0], comparacion[0], null);
                Dto.Cuenta cercana = e.huchaMasCercana();
                double ritmo = cercana == null ? 0 : Ritmos.semanal(paga[0], cercana.id, movimientos);
                Estado listo = new Estado(false, saldo[0], cambio[0], recompensas, compras, huchas, inflacion[0],
                        presupuesto[0], e.tarea, tareas, ritmo, deseos, puedeDesear[0], suscripciones, puedeSuscribir[0],
                        comparacion[0], null);
                recordar(listo);
                estado.setValue(listo);
            }
        });
        cliente.enviar(cliente.api().obtenerPaga(familiaId, miembroId), new RecogerOpcional<>(espera, p -> paga[0] = p));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, "APROBADA"),
                new Recoger<>(espera, aprobadas::addAll));
        // Las de esta semana también cuentan: así salen todas sus tareas, no solo las ya aprobadas.
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new Recoger<>(espera, actuales::addAll));
        cliente.enviar(cliente.api().obtenerInflacion(familiaId), new RecogerOpcional<>(espera, r -> inflacion[0] = r));
        cliente.enviar(cliente.api().obtenerPresupuesto(familiaId, miembroId, "actual"),
                new RecogerOpcional<>(espera, p -> presupuesto[0] = p));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new ClienteApi.Resultado<List<Dto.Cuenta>>() {
            @Override
            public void ok(List<Dto.Cuenta> cuentas) {
                for (Dto.Cuenta c : cuentas) {
                    if ("MONEDERO".equals(c.tipo)) {
                        saldo[0] = c.saldo;
                    } else if ("HUCHA".equals(c.tipo)) {
                        huchas.add(c);
                    }
                }
                cargarMovimientosCercana(huchas, movimientos, espera);
            }

            @Override
            public void error(ErrorApi e) {
                espera.error(e);
            }
        });
        cliente.enviar(cliente.api().listarRecompensas(familiaId), new Recoger<>(espera, recompensas::addAll));
        cliente.enviar(cliente.api().listarCompras(familiaId, null), new Recoger<>(espera, compras::addAll));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> cambio[0] = f.monedasPorEuro));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new ClienteApi.Resultado<List<Dto.MecanicaMiembro>>() {
            @Override
            public void ok(List<Dto.MecanicaMiembro> lista) {
                Dto.MecanicaMiembro c = Desbloqueos.buscar(lista, "COMPARAR_PRECIOS");
                if (c == null || !c.desbloqueada()) {
                    espera.ok();
                    return;
                }
                // Si falla, la tienda sigue sin la comparación.
                cliente.enviar(cliente.api().obtenerComparacion(familiaId), new ClienteApi.Resultado<Dto.Comparacion>() {
                    @Override
                    public void ok(Dto.Comparacion r) {
                        comparacion[0] = r;
                        espera.ok();
                    }

                    @Override
                    public void error(ErrorApi e) {
                        espera.ok();
                    }
                });
            }

            @Override
            public void error(ErrorApi e) {
                espera.error(e);
            }
        });
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new Recoger<>(espera, lista -> {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(lista, "LISTA_DESEOS");
            puedeDesear[0] = m != null && m.desbloqueada();
            Dto.MecanicaMiembro s = Desbloqueos.buscar(lista, "SUSCRIPCIONES");
            puedeSuscribir[0] = s != null && s.desbloqueada();
        }));
        cliente.enviar(cliente.api().listarSuscripciones(familiaId, null), new Recoger<>(espera, lista -> {
            for (Dto.Suscripcion s : lista) {
                suscripciones.put(s.recompensaId, s);
            }
        }));
        cliente.enviar(cliente.api().listarDeseos(familiaId, "ESPERANDO"), new Recoger<>(espera, lista -> {
            for (Dto.Deseo d : lista) {
                deseos.put(d.recompensaId, d);
            }
        }));
    }

    /**
     * Los movimientos de las últimas semanas de la hucha más cercana, para su ritmo de ahorro. Cuenta
     * como la llamada de las cuentas; si falla, se sigue sin ritmo.
     */
    private void cargarMovimientosCercana(List<Dto.Cuenta> huchas, List<Dto.Movimiento> movimientos, Espera espera) {
        Dto.Cuenta cercana = new Estado(false, 0, 10, Collections.emptyList(), Collections.emptyList(), huchas, null,
                null, null, Collections.emptyList(), 0, Collections.emptyMap(), false, Collections.emptyMap(), false, null, null).huchaMasCercana();
        if (cercana == null) {
            espera.ok();
            return;
        }
        String desde = LocalDate.now().minusDays(Ritmos.DIAS).toString();
        cliente.enviar(cliente.api().listarMovimientos(familiaId, cercana.id, desde, 100),
                new ClienteApi.Resultado<Dto.PaginaMovimientos>() {
                    @Override
                    public void ok(Dto.PaginaMovimientos pagina) {
                        if (pagina.contenido != null) {
                            movimientos.addAll(pagina.contenido);
                        }
                        espera.ok();
                    }

                    @Override
                    public void error(ErrorApi e) {
                        espera.ok();
                    }
                });
    }

    /** «Ahorrar para esto»: una hucha con el nombre, el icono y el precio de la recompensa como meta. */
    void ahorrarPara(Dto.Recompensa r, Consumer<Long> creada) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearHucha(familiaId, new Dto.NuevaHucha(r.nombre, r.precio, r.icono)),
                h -> creada.accept(h.id));
    }

    /** Compra al precio que el hijo ha visto; si ha cambiado, el servidor responde PRECIO_CAMBIADO. */
    /**
     * Cuánto ha subido por la inflación una recompensa; null si no ha subido o si no se ha podido
     * saber (la compra sigue igual: es un dato para aprender, no hace falta para comprar).
     */
    void subidaPorInflacion(Dto.Recompensa r, Consumer<Precios.Subida> listo) {
        cliente.enviar(cliente.api().historialPrecios(familiaId, r.id),
                new ClienteApi.Resultado<List<Dto.PrecioHistorico>>() {
                    @Override
                    public void ok(List<Dto.PrecioHistorico> historial) {
                        listo.accept(Precios.porInflacion(historial));
                    }

                    @Override
                    public void error(ErrorApi e) {
                        listo.accept(null);
                    }
                });
    }

    /** {@code pack}: comprar el pack de la recompensa (COMPARAR_PRECIOS) en vez de una unidad. */
    void comprar(Dto.Recompensa r, boolean pack) {
        estado.setValue(estado.getValue().conCarga(true, null));
        long precio = pack ? r.packPrecio : r.precio;
        String operacion = "comprar " + r.id + (pack ? " pack" : "") + " a " + precio;
        accion(cliente.api().comprarRecompensa(familiaId, clave(operacion), new Dto.NuevaCompra(r.id, precio, pack)),
                operacion, compra -> {
                    Sonidos.bellotas(getApplication(), precio);
                    mostrarMensaje(compra.mensajeCosteOportunidad);
                });
    }

    /** El resultado del reto de comparar, con su propio título (no es una pausa antes de gastar). */
    private final MutableLiveData<UnaVez<String>> resultadoComparacion = new MutableLiveData<>();
    /** La suscripción recién hecha, para enseñarla en la hoja de la tienda (no en un párrafo). */
    private final MutableLiveData<UnaVez<Dto.Suscripcion>> suscrito = new MutableLiveData<>();

    LiveData<UnaVez<Dto.Suscripcion>> suscrito() {
        return suscrito;
    }

    LiveData<UnaVez<String>> resultadoComparacion() {
        return resultadoComparacion;
    }

    void responderComparacion(Dto.Comparacion c, String respuesta) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().responderComparacion(familiaId, c.id, new Dto.RespuestaComparacion(respuesta)), r -> {
            Dto.Comparacion.Oferta buena = "A".equals(r.correcta) ? r.a : r.b;
            Dto.Comparacion.Oferta mala = "A".equals(r.correcta) ? r.b : r.a;
            resultadoComparacion.setValue(new UnaVez<>(getApplication().getString(Boolean.TRUE.equals(r.acertada)
                    ? R.string.comparacion_acierto
                            : R.string.comparacion_fallo, r.correcta, Packs.unitario(buena.precio, buena.unidades),
                    Packs.unitario(mala.precio, mala.unidades))));
        });
    }

    /** Apunta la recompensa en su lista de deseos: no podrá comprarla hasta que pase la espera. */
    void apuntarDeseo(Dto.Recompensa r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().apuntarDeseo(familiaId, new Dto.NuevoDeseo(r.id)),
                d -> mostrarMensaje(getApplication().getString(R.string.deseo_apuntado, r.nombre,
                        Textos.fechaHora(d.disponibleEn))));
    }

    /** Lo quita de la lista; si ya había esperado, le dice lo que se ha ahorrado por pensárselo. */
    void descartarDeseo(Dto.Deseo d) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().descartarDeseo(familiaId, d.id), x -> {
            if (d.disponible) {
                mostrarMensaje(getApplication().getString(R.string.deseo_pensado, d.nombreRecompensa,
                        Textos.monedas(getApplication(), d.precioActual)));
            }
        });
    }

    void suscribirse(Dto.Recompensa r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().suscribirse(familiaId, new Dto.NuevaSuscripcion(r.id)),
                s -> suscrito.setValue(new UnaVez<>(s)));
    }

    /** Darse de baja (ACTIVA → CANCELADA) o reactivar una pausada (paga la semana). */
    void cambiarSuscripcion(Dto.Suscripcion s, boolean baja) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cambiarEstadoSuscripcion(familiaId, s.id,
                new Dto.EstadoSuscripcion(baja ? "CANCELADA" : "ACTIVA")), x -> {
                    if (baja) {
                        mostrarMensaje(getApplication().getString(R.string.suscripcion_baja, s.nombreRecompensa,
                                Textos.monedas(getApplication(), s.alAnio)));
                    }
                });
    }

    void canjear(long monedas) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "canjear " + monedas;
        accion(cliente.api().canjearEuros(familiaId, clave(operacion), new Dto.Cantidad(monedas)), operacion, null);
    }
}
