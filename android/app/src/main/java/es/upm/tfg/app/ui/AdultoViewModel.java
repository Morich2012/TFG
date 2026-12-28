package es.upm.tfg.app.ui;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import retrofit2.Call;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Momentos;
import es.upm.tfg.app.datos.Resumenes;

/**
 * Inicio del adulto. Primero lo que espera por él (tareas entregadas para aprobar, compras para
 * entregar y euros que debe) y debajo un resumen de cada hijo: nivel, reto, monedero y huchas.
 * Aprobar paga la recompensa en el servidor (RF-08).
 */
public class AdultoViewModel extends AndroidViewModel {

    /** Algo que el adulto tiene que hacer. Solo uno de los cuatro datos está puesto. */
    static final class Pendiente {
        final Dto.Asignacion tarea;
        final Dto.Compra compra;
        final Dto.PagoPendiente pago;
        final Dto.Donacion donacion;
        final Dto.Adelanto adelanto;
        /** Un servicio que el hijo dice haber hecho (los pendientes nuevos se añaden con su constructor). */
        Dto.Contrato contrato;
        /** Un préstamo entre hermanos ya aceptado, a falta de que un adulto lo apruebe. */
        Dto.Prestamo prestamo;
        final Dto.Miembro hijo;

        Pendiente(Dto.Asignacion tarea, Dto.Compra compra, Dto.PagoPendiente pago, Dto.Miembro hijo) {
            this(tarea, compra, pago, null, null, hijo);
        }

        Pendiente(Dto.Donacion donacion, Dto.Miembro hijo) {
            this(null, null, null, donacion, null, hijo);
        }

        Pendiente(Dto.Adelanto adelanto, Dto.Miembro hijo) {
            this(null, null, null, null, adelanto, hijo);
        }

        Pendiente(Dto.Contrato contrato, Dto.Miembro hijo) {
            this(null, null, null, null, null, hijo);
            this.contrato = contrato;
        }

        Pendiente(Dto.Prestamo prestamo, Dto.Miembro hijo) {
            this(null, null, null, null, null, hijo);
            this.prestamo = prestamo;
        }

        private Pendiente(Dto.Asignacion tarea, Dto.Compra compra, Dto.PagoPendiente pago, Dto.Donacion donacion,
                Dto.Adelanto adelanto, Dto.Miembro hijo) {
            this.adelanto = adelanto;
            this.tarea = tarea;
            this.compra = compra;
            this.pago = pago;
            this.donacion = donacion;
            this.hijo = hijo;
        }

        String clave() {
            return tarea != null ? "t" + tarea.id : compra != null ? "c" + compra.id
                    : pago != null ? "p" + pago.id : donacion != null ? "d" + donacion.id
                    : adelanto != null ? "a" + adelanto.id : prestamo != null ? "l" + prestamo.id : "s" + contrato.id;
        }
    }

    /** Tarjeta de un hijo en el inicio: monedero, su hucha más avanzada, sus tareas de hoy y lo que hay que revisar. */
    static final class ResumenHijo {
        final Dto.Miembro hijo;
        final long monedero;
        final long enHuchas;
        final Dto.Reto reto;
        /** null si no tiene ninguna hucha con meta. */
        final Dto.Cuenta hucha;
        final int hoyHechas;
        final int hoyTotal;
        final int porRevisar;

        ResumenHijo(Dto.Miembro hijo, long monedero, long enHuchas, Dto.Reto reto, Dto.Cuenta hucha, int[] hoy,
                int porRevisar) {
            this.hijo = hijo;
            this.monedero = monedero;
            this.enHuchas = enHuchas;
            this.reto = reto;
            this.hucha = hucha;
            this.hoyHechas = hoy[0];
            this.hoyTotal = hoy[1];
            this.porRevisar = porRevisar;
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
    private final MutableLiveData<Estado> estado = new MutableLiveData<>();
    /**
     * Lo último que se cargó de esta familia: al volver al Inicio desde otra pestaña se crea un modelo
     * nuevo, que así arranca con los datos de verdad mientras recarga en vez de vacío.
     */
    private static Estado ultimo;
    private static long ultimoDe = -1;
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();
    /**
     * Una Idempotency-Key por asignación aprobada. Si la respuesta se pierde y el adulto vuelve a
     * pulsar, se reenvía la misma clave y el servidor no paga dos veces.
     */
    private final Map<Long, String> claves = new HashMap<>();

    /** Lo que cada hijo ha conseguido y los padres aún no han visto (hucha llena, reto, logro). */
    static final class MomentosHijo {
        final Dto.Miembro hijo;
        final List<Momentos.Momento> momentos;

        MomentosHijo(Dto.Miembro hijo, List<Momentos.Momento> momentos) {
            this.hijo = hijo;
            this.momentos = Collections.unmodifiableList(new ArrayList<>(momentos));
        }
    }

    /** La primera vez en este móvil solo se enseña lo de la última semana. */
    private static final Duration PRIMERA_VEZ = Duration.ofDays(7);
    private final MutableLiveData<List<MomentosHijo>> momentos = new MutableLiveData<>(Collections.emptyList());

    public AdultoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        familiaId = tfg.almacen().sesion().familiaId;
        synchronized (AdultoViewModel.class) {
            estado.setValue(ultimo != null && ultimoDe == familiaId ? ultimo.conCarga(false, null)
                    : new Estado(false, false, Collections.emptyList(), Collections.emptyList(), null));
        }
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    LiveData<List<MomentosHijo>> momentos() {
        return momentos;
    }

    private SharedPreferences vistos() {
        return getApplication().getSharedPreferences("momentos", Context.MODE_PRIVATE);
    }

    private String claveVisto(long hijoId) {
        return "visto-" + familiaId + "-" + hijoId;
    }

    /**
     * Los momentos de cada hijo salen de su historial de experiencia (sin cambios en el servidor).
     * Si falla, la tarjeta no sale: no es imprescindible.
     */
    private void cargarMomentos(List<Dto.Miembro> hijos) {
        List<MomentosHijo> lista = new ArrayList<>();
        if (hijos.isEmpty()) {
            momentos.setValue(lista);
            return;
        }
        Espera espera = new Espera(hijos.size(), error -> momentos.setValue(lista));
        for (Dto.Miembro h : hijos) {
            cliente.enviar(cliente.api().historialExperiencia(familiaId, h.id, 0, 30),
                    new ClienteApi.Resultado<Dto.PaginaEventos>() {
                        @Override
                        public void ok(Dto.PaginaEventos pagina) {
                            String visto = vistos().getString(claveVisto(h.id),
                                    Instant.now().minus(PRIMERA_VEZ).toString());
                            List<Momentos.Momento> nuevos = Momentos.nuevos(pagina.contenido, visto);
                            if (!nuevos.isEmpty()) {
                                lista.add(new MomentosHijo(h, nuevos));
                            }
                            espera.ok();
                        }

                        @Override
                        public void error(ErrorApi e) {
                            espera.ok();
                        }
                    });
        }
    }

    /** Manda una felicitación; al llegar, {@code enviada} (p. ej. para avisar y quitar la tarjeta). */
    void felicitar(long hijoId, String texto, String motivo, Runnable enviada) {
        cliente.enviar(cliente.api().felicitar(familiaId, hijoId, new Dto.NuevaFelicitacion(texto, motivo)),
                new ClienteApi.Resultado<Dto.Felicitacion>() {
                    @Override
                    public void ok(Dto.Felicitacion f) {
                        enviada.run();
                    }

                    @Override
                    public void error(ErrorApi e) {
                        aviso.setValue(new Aviso(e));
                    }
                });
    }

    /** Los padres ya lo han visto: no vuelve a salir. */
    void visto(MomentosHijo m) {
        String antes = vistos().getString(claveVisto(m.hijo.id), null);
        vistos().edit().putString(claveVisto(m.hijo.id), Momentos.masReciente(m.momentos, antes)).apply();
        List<MomentosHijo> lista = new ArrayList<>(momentos.getValue());
        lista.remove(m);
        momentos.setValue(lista);
    }

    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Miembro> miembros = new ArrayList<>();
        List<Dto.Cuenta> cuentas = new ArrayList<>();
        List<Dto.Asignacion> hechas = new ArrayList<>();
        List<Dto.Compra> compras = new ArrayList<>();
        List<Dto.PagoPendiente> pagos = new ArrayList<>();
        List<Dto.Reto> retos = new ArrayList<>();
        List<Dto.Donacion> donaciones = new ArrayList<>();
        List<Dto.Adelanto> adelantos = new ArrayList<>();
        List<Dto.Contrato> contratos = new ArrayList<>();
        List<Dto.Prestamo> prestamos = new ArrayList<>();
        List<Dto.Asignacion> deHoy = new ArrayList<>();
        Espera espera = new Espera(11, error -> {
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
            for (Dto.Donacion d : donaciones) {
                pendientes.add(new Pendiente(d, hijo(porId, d.hijoId)));
            }
            for (Dto.Adelanto a : adelantos) {
                pendientes.add(new Pendiente(a, hijo(porId, a.hijoId)));
            }
            for (Dto.Contrato c : contratos) {
                pendientes.add(new Pendiente(c, hijo(porId, c.hijoId)));
            }
            for (Dto.Prestamo l : prestamos) {
                pendientes.add(new Pendiente(l, hijo(porId, l.prestatarioId)));
            }
            Map<Long, Long> monederos = Resumenes.monederos(cuentas);
            Map<Long, Long> huchas = Resumenes.enHuchas(cuentas);
            List<ResumenHijo> hijos = new ArrayList<>();
            for (Dto.Miembro m : miembros) {
                if (!m.esAdulto()) {
                    hijos.add(new ResumenHijo(m, monederos.getOrDefault(m.id, 0L), huchas.getOrDefault(m.id, 0L),
                            Resumenes.retoActual(retos, m.id), Resumenes.huchaDestacada(cuentas, m.id),
                            Resumenes.hoy(deHoy, m.id), Resumenes.porRevisar(hechas, m.id)));
                }
            }
            Estado listo = new Estado(false, true, pendientes, hijos, null);
            synchronized (AdultoViewModel.class) {
                ultimo = listo;
                ultimoDe = familiaId;
            }
            estado.setValue(listo);
            List<Dto.Miembro> soloHijos = new ArrayList<>();
            for (ResumenHijo h : hijos) {
                soloHijos.add(h.hijo);
            }
            cargarMomentos(soloHijos);
        });

        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros::addAll));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas::addAll));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, "HECHA"), new Recoger<>(espera, hechas::addAll));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new Recoger<>(espera, deHoy::addAll));
        cliente.enviar(cliente.api().listarCompras(familiaId, "PEDIDA"), new Recoger<>(espera, compras::addAll));
        cliente.enviar(cliente.api().listarPagosPendientes(familiaId), new Recoger<>(espera, pagos::addAll));
        cliente.enviar(cliente.api().listarRetos(familiaId, null), new Recoger<>(espera, retos::addAll));
        cliente.enviar(cliente.api().listarDonaciones(familiaId, "PENDIENTE"), new Recoger<>(espera, donaciones::addAll));
        cliente.enviar(cliente.api().listarAdelantos(familiaId, "PEDIDO"), new Recoger<>(espera, adelantos::addAll));
        cliente.enviar(cliente.api().listarContratos(familiaId, "HECHO"), new Recoger<>(espera, contratos::addAll));
        cliente.enviar(cliente.api().listarPrestamos(familiaId, "ACEPTADO"), new Recoger<>(espera, prestamos::addAll));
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

    void pagarServicio(Dto.Contrato c) {
        accion(cliente.api().cambiarEstadoContrato(familiaId, c.id, new Dto.EstadoContrato("PAGADO")), null);
    }

    void resolverPrestamo(Dto.Prestamo l, boolean aprobado) {
        accion(cliente.api().cambiarEstadoPrestamo(familiaId, l.id, new Dto.EstadoPrestamo(aprobado ? "ACTIVO" : "RECHAZADO")),
                null);
    }

    void resolverAdelanto(Dto.Adelanto a, boolean aprobado) {
        accion(cliente.api().resolverAdelanto(familiaId, a.id, new Dto.ResolucionAdelanto(aprobado)), null);
    }

    /** {@code duplicar}: la familia pone lo mismo que el hijo. */
    void entregarDonacion(Dto.Donacion d, boolean duplicar) {
        accion(cliente.api().entregarDonacion(familiaId, d.id,
                new Dto.EntregaDonacion(duplicar ? d.importeCentimos : 0)), null);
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
