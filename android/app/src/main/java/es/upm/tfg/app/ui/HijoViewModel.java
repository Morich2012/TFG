package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Datos de las pestañas Inicio, Tareas y Yo del hijo: el saldo de su monedero, sus huchas, sus tareas
 * de hoy, sus retos, su nivel y qué mecánicas tiene desbloqueadas (RF-25). Vive mientras la pantalla exista (sobrevive a girar el
 * móvil) y siempre recarga del servidor, que es quien lleva los saldos.
 */
public class HijoViewModel extends AndroidViewModel {

    /** Foto inmutable de lo que hay que pintar. */
    static final class Estado {
        final boolean cargando;
        final Long saldo;
        final List<Dto.Cuenta> huchas;
        final List<Dto.Asignacion> tareas;
        final List<Dto.Reto> retos;
        /** null hasta que llega. */
        final Dto.Progreso progreso;
        /** null hasta que llega: mientras, la app no bloquea nada (el servidor decide). */
        final List<Dto.MecanicaMiembro> mecanicas;
        /** null si no tiene paga. */
        final Dto.ReglaPaga paga;
        /** Sus vídeos de Aprende (llaves de las mecánicas y pendientes); null hasta que llegan. */
        final List<Dto.Video> videos;
        final ErrorApi error;

        Estado(boolean cargando, Long saldo, List<Dto.Cuenta> huchas, List<Dto.Asignacion> tareas,
                List<Dto.Reto> retos, Dto.Progreso progreso, List<Dto.MecanicaMiembro> mecanicas, Dto.ReglaPaga paga,
                List<Dto.Video> videos, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.tareas = Collections.unmodifiableList(new ArrayList<>(tareas));
            this.retos = Collections.unmodifiableList(new ArrayList<>(retos));
            this.progreso = progreso;
            this.mecanicas = mecanicas == null ? null : Collections.unmodifiableList(new ArrayList<>(mecanicas));
            this.paga = paga;
            this.videos = videos == null ? null : Collections.unmodifiableList(new ArrayList<>(videos));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, huchas, tareas, retos, progreso, mecanicas, paga, videos, error);
        }

        boolean tieneHuchas() {
            return !huchas.isEmpty();
        }

        /** Vídeos pendientes: llaves de sus pantallas y recomendados (vacío si aún no se sabe). */
        List<Dto.Video> videosPendientes() {
            return Llaves.pendientes(videos, mecanicas);
        }

        int nivel() {
            return progreso == null ? 1 : progreso.nivel;
        }

        int etapa() {
            return progreso == null || progreso.etapa == null ? 1 : progreso.etapa;
        }
    }

    private final ClienteApi cliente;
    private final long familiaId;
    private final long miembroId;
    /**
     * Lo último que se cargó de este hijo, para que una pestaña nueva (Yo, Tareas) arranque con sus
     * datos de verdad mientras recarga, y no con «nivel 1» y listas vacías durante un momento.
     */
    private static Estado ultimo;
    private static String ultimoDe;

    private final MutableLiveData<Estado> estado = new MutableLiveData<>();
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();
    /** La tarea que acaba de marcar como hecha, para la animación de la ardilla (una sola vez). */
    private final MutableLiveData<UnaVez<Dto.Asignacion>> hecha = new MutableLiveData<>();

    public HijoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        SesionGuardada s = tfg.almacen().sesion();
        familiaId = s.familiaId;
        miembroId = s.miembroId;
        estado.setValue(guardado(familiaId + "-" + miembroId));
    }

    /** El último estado de ese hijo, o uno vacío si es otro (o la primera vez). */
    private static synchronized Estado guardado(String clave) {
        if (ultimo != null && clave.equals(ultimoDe)) {
            return ultimo.conCarga(false, null);
        }
        return new Estado(false, null, Collections.<Dto.Cuenta>emptyList(), Collections.<Dto.Asignacion>emptyList(),
                Collections.<Dto.Reto>emptyList(), null, null, null, null, null);
    }

    private static synchronized void guardar(String clave, Estado e) {
        if (e.error == null && e.progreso != null) {
            ultimo = e;
            ultimoDe = clave;
        }
    }

    LiveData<Estado> estado() {
        return estado;
    }

    /** Felicitaciones sin leer, de la más nueva a la más antigua. */
    private final MutableLiveData<List<Dto.Felicitacion>> felicitaciones =
            new MutableLiveData<>(Collections.emptyList());

    LiveData<List<Dto.Felicitacion>> felicitaciones() {
        return felicitaciones;
    }

    /** Todas las del último año (leídas o no), para el historial de «Yo». */
    private final MutableLiveData<List<Dto.Felicitacion>> historial = new MutableLiveData<>(Collections.emptyList());

    LiveData<List<Dto.Felicitacion>> historial() {
        return historial;
    }

    void cargarHistorial() {
        cliente.enviar(cliente.api().listarFelicitaciones(familiaId, miembroId, false),
                new ClienteApi.Resultado<List<Dto.Felicitacion>>() {
                    @Override
                    public void ok(List<Dto.Felicitacion> lista) {
                        historial.setValue(lista);
                    }

                    @Override
                    public void error(ErrorApi e) {
                        // sin historial: no es imprescindible
                    }
                });
    }

    /** Aparte del resto: si falla, el inicio se enseña igual, sin felicitación. */
    private void cargarFelicitaciones() {
        cliente.enviar(cliente.api().listarFelicitaciones(familiaId, miembroId, true),
                new ClienteApi.Resultado<List<Dto.Felicitacion>>() {
                    @Override
                    public void ok(List<Dto.Felicitacion> lista) {
                        felicitaciones.setValue(lista);
                    }

                    @Override
                    public void error(ErrorApi e) {
                        // sin felicitaciones; el resto de la pantalla ya avisa si no hay conexión
                    }
                });
    }

    /** La marca como leída (queda en «Yo») y la quita del inicio sin esperar al servidor. */
    void leer(Dto.Felicitacion f) {
        List<Dto.Felicitacion> lista = new ArrayList<>(felicitaciones.getValue());
        lista.remove(f);
        felicitaciones.setValue(lista);
        cliente.enviar(cliente.api().leerFelicitacion(familiaId, f.id), new ClienteApi.Resultado<Dto.Felicitacion>() {
            @Override
            public void ok(Dto.Felicitacion leida) {
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargarFelicitaciones();
            }
        });
    }

    LiveData<UnaVez<Dto.Asignacion>> hecha() {
        return hecha;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    void cargar() {
        Estado antes = estado.getValue();
        estado.setValue(antes.conCarga(true, null));
        cargarFelicitaciones();
        Long[] saldo = {antes.saldo};
        List<Dto.Cuenta> huchas = new ArrayList<>(antes.huchas);
        List<Dto.Asignacion> tareas = new ArrayList<>(antes.tareas);
        List<Dto.Reto> retos = new ArrayList<>(antes.retos);
        Dto.Progreso[] progreso = {antes.progreso};
        List<Dto.MecanicaMiembro> mecanicas = antes.mecanicas == null ? null : new ArrayList<>(antes.mecanicas);
        List<Dto.MecanicaMiembro> nuevas = new ArrayList<>();
        boolean[] llegaronMecanicas = {false};
        Dto.ReglaPaga[] paga = {antes.paga};
        @SuppressWarnings("unchecked")
        List<Dto.Video>[] videos = new List[] {antes.videos};
        Espera espera = new Espera(7, error -> {
            Estado nuevo = new Estado(false, saldo[0], huchas, tareas, retos, progreso[0],
                    llegaronMecanicas[0] ? nuevas : mecanicas, paga[0], videos[0], error);
            guardar(familiaId + "-" + miembroId, nuevo);
            estado.setValue(nuevo);
        });

        cliente.enviar(cliente.api().listarVideos(familiaId, null),
                new ModeloBase.Recoger<>(espera, v -> videos[0] = v));
        cliente.enviar(cliente.api().obtenerPaga(familiaId, miembroId),
                new ModeloBase.RecogerOpcional<>(espera, p -> paga[0] = p));

        cliente.enviar(cliente.api().listarCuentas(familiaId), new ModeloBase.Recoger<>(espera, cuentas -> {
            // El servidor solo devuelve al hijo sus propias cuentas.
            huchas.clear();
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    huchas.add(c);
                }
            }
        }));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new ModeloBase.Recoger<>(espera, lista -> {
            tareas.clear();
            tareas.addAll(lista);
        }));
        cliente.enviar(cliente.api().listarRetos(familiaId, miembroId), new ModeloBase.Recoger<>(espera, lista -> {
            retos.clear();
            retos.addAll(lista);
        }));
        cliente.enviar(cliente.api().obtenerProgreso(familiaId, miembroId),
                new ModeloBase.Recoger<>(espera, p -> progreso[0] = p));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new ModeloBase.Recoger<>(espera, lista -> {
            nuevas.addAll(lista);
            llegaronMecanicas[0] = true;
        }));
    }

    /** El hijo marca la tarea como hecha; queda a la espera de que un adulto la revise. */
    /** Acepta un reto propuesto desde la pestaña Tareas. */
    void aceptarReto(Dto.Reto r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        cliente.enviar(cliente.api().aceptarReto(familiaId, r.id), new ClienteApi.Resultado<Dto.Reto>() {
            @Override
            public void ok(Dto.Reto aceptado) {
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargar();
            }
        });
    }

    void marcarHecha(Dto.Asignacion a) {
        estado.setValue(estado.getValue().conCarga(true, null));
        cliente.enviar(cliente.api().marcarHecha(familiaId, a.id), new ClienteApi.Resultado<Dto.Asignacion>() {
            @Override
            public void ok(Dto.Asignacion actualizada) {
                hecha.setValue(new UnaVez<>(actualizada.recompensa > 0 ? actualizada : a));
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargar(); // p. ej. ya estaba entregada desde otro móvil: se muestra lo que hay
            }
        });
    }
}
