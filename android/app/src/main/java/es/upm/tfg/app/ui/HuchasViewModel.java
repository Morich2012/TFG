package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Ritmos;

/**
 * Huchas del hijo (RF-18) y la regla de interés de la familia (RF-19), para explicarle cuánto
 * ganará si no las toca.
 */
public class HuchasViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final long saldo;
        final List<Dto.Cuenta> huchas;
        /** null si la familia aún no tiene interés. */
        final Dto.ReglaInteres interes;
        /** Si el hijo tiene la mecánica HUCHA_BLOQUEADA (RF-20) y con qué premio semanal. */
        final boolean puedeBloquear;
        final int bloqueoPbSemanal;
        /** Si tiene la mecánica HUCHA_SOLIDARIA, y el cambio de la familia para enseñar euros. */
        final boolean puedeDonar;
        final int monedasPorEuro;
        /** Monedas por semana que entran en cada hucha (por id), para estimar cuándo se llena. */
        final Map<Long, Double> ritmos;
        /** Huchas cuyo ritmo sale de la paga. */
        final Set<Long> conPaga;
        /** La última donación de cada hucha solidaria (por id de hucha), pendiente o entregada. */
        final Map<Long, Dto.Donacion> donaciones;
        final ErrorApi error;

        Estado(boolean cargando, long saldo, List<Dto.Cuenta> huchas, Dto.ReglaInteres interes, boolean puedeBloquear,
                int bloqueoPbSemanal, boolean puedeDonar, int monedasPorEuro, Map<Long, Double> ritmos,
                Set<Long> conPaga, Map<Long, Dto.Donacion> donaciones, ErrorApi error) {
            this.donaciones = Collections.unmodifiableMap(new HashMap<>(donaciones));
            this.puedeDonar = puedeDonar;
            this.monedasPorEuro = monedasPorEuro;
            this.cargando = cargando;
            this.saldo = saldo;
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.interes = interes;
            this.puedeBloquear = puedeBloquear;
            this.bloqueoPbSemanal = bloqueoPbSemanal;
            this.ritmos = Collections.unmodifiableMap(new HashMap<>(ritmos));
            this.conPaga = Collections.unmodifiableSet(new HashSet<>(conPaga));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, huchas, interes, puedeBloquear, bloqueoPbSemanal, puedeDonar,
                    monedasPorEuro, ritmos, conPaga, donaciones, error);
        }

        boolean hayInteres() {
            return interes != null && Boolean.TRUE.equals(interes.activa);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, 0, Collections.emptyList(), null, false, 0, false, 10, Collections.emptyMap(),
                    Collections.emptySet(), Collections.emptyMap(), null));

    /** La hucha que acaba de llegar a su meta, para celebrarlo a pantalla completa. */
    private final MutableLiveData<UnaVez<Dto.Cuenta>> llena = new MutableLiveData<>();

    public HuchasViewModel(@NonNull Application app) {
        super(app);
        estado.setValue(recordado(estado.getValue()));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<UnaVez<Dto.Cuenta>> llena() {
        return llena;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        long[] saldo = {0};
        List<Dto.Cuenta> huchas = new ArrayList<>();
        Dto.ReglaInteres[] interes = {null};
        boolean[] puedeBloquear = {false};
        boolean[] puedeDonar = {false};
        int[] pb = {0};
        int[] mpe = {10};
        Dto.ReglaPaga[] paga = {null};
        Map<Long, List<Dto.Movimiento>> movimientos = new HashMap<>();
        Map<Long, Dto.Donacion> donaciones = new HashMap<>();
        Espera espera = new Espera(8, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
                return;
            }
            Map<Long, Double> ritmos = new HashMap<>();
            Set<Long> conPaga = new HashSet<>();
            for (Dto.Cuenta h : huchas) {
                ritmos.put(h.id, Ritmos.semanal(paga[0], h.id, movimientos.get(h.id)));
                if (Ritmos.dePaga(paga[0], h.id)) {
                    conPaga.add(h.id);
                }
            }
            Estado listo = new Estado(false, saldo[0], huchas, interes[0], puedeBloquear[0], pb[0], puedeDonar[0], mpe[0],
                    ritmos, conPaga, donaciones, null);
            recordar(listo);
            estado.setValue(listo);
        });
        for (String e : new String[] {"PENDIENTE", "ENTREGADA"}) {
            cliente.enviar(cliente.api().listarDonaciones(familiaId, e), new Recoger<>(espera, lista -> {
                for (Dto.Donacion d : lista) {
                    Dto.Donacion antes = donaciones.get(d.huchaId);
                    if (antes == null || antes.id < d.id) {
                        donaciones.put(d.huchaId, d);
                    }
                }
            }));
        }
        cliente.enviar(cliente.api().obtenerPaga(familiaId, miembroId), new RecogerOpcional<>(espera, p -> paga[0] = p));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new Recoger<>(espera, lista -> {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(lista, "HUCHA_BLOQUEADA");
            puedeBloquear[0] = m != null && m.desbloqueada();
            Dto.MecanicaMiembro s = Desbloqueos.buscar(lista, "HUCHA_SOLIDARIA");
            puedeDonar[0] = s != null && s.desbloqueada();
        }));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> {
            pb[0] = f.bloqueoPbSemanal;
            mpe[0] = f.monedasPorEuro;
        }));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    huchas.add(c);
                }
            }
            cargarMovimientos(huchas, movimientos, espera);
        }));
        cliente.enviar(cliente.api().obtenerInteres(familiaId), new ClienteApi.Resultado<Dto.ReglaInteres>() {
            @Override
            public void ok(Dto.ReglaInteres r) {
                interes[0] = r;
                espera.ok();
            }

            @Override
            public void error(ErrorApi e) {
                // Sin regla (404) no es un error: simplemente las huchas no dan interés.
                if ("NO_ENCONTRADO".equals(e.codigo())) {
                    espera.ok();
                } else {
                    espera.error(e);
                }
            }
        });
    }

    /**
     * Lo que ha entrado y salido de cada hucha en las últimas semanas; cuenta como una llamada en
     * {@code espera}. Si falla, la hucha se queda sin estimación, pero la pantalla se enseña igual.
     */
    private void cargarMovimientos(List<Dto.Cuenta> huchas, Map<Long, List<Dto.Movimiento>> movimientos, Espera espera) {
        if (huchas.isEmpty()) {
            espera.ok();
            return;
        }
        String desde = LocalDate.now().minusDays(Ritmos.DIAS).toString();
        Espera todas = new Espera(huchas.size(), error -> espera.ok());
        for (Dto.Cuenta h : huchas) {
            cliente.enviar(cliente.api().listarMovimientos(familiaId, h.id, desde, 100),
                    new ClienteApi.Resultado<Dto.PaginaMovimientos>() {
                        @Override
                        public void ok(Dto.PaginaMovimientos pagina) {
                            movimientos.put(h.id, pagina.contenido);
                            todas.ok();
                        }

                        @Override
                        public void error(ErrorApi e) {
                            todas.ok();
                        }
                    });
        }
    }

    /** {@code causa} null: hucha normal; si no, solidaria. */
    void crear(String nombre, long meta, String causa, String icono) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearHucha(familiaId, new Dto.NuevaHucha(nombre, meta, icono, causa)), null);
    }

    /** Dona de una hucha solidaria; al acabar le explica qué pasa ahora con el dinero. */
    void donar(Dto.Cuenta hucha, long cantidad) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "donar " + cantidad + " de " + hucha.id;
        accion(cliente.api().donarHucha(familiaId, hucha.id, clave(operacion), new Dto.Cantidad(cantidad)), operacion,
                d -> mostrarMensaje(getApplication().getString(R.string.donacion_hecha,
                        Finanzas.euros(d.importeCentimos), d.causa)));
    }

    void aportar(Dto.Cuenta hucha, long cantidad) {
        estado.setValue(estado.getValue().conCarga(true, null));
        long antes = hucha.saldo;
        String operacion = "aportar " + cantidad + " a " + hucha.id;
        accion(cliente.api().aportarHucha(familiaId, hucha.id, clave(operacion), new Dto.Cantidad(cantidad)), operacion,
                m -> {
                    Sonidos.bellotas(getApplication(), cantidad);
                    if (hucha.meta != null && antes < hucha.meta && antes + cantidad >= hucha.meta) {
                        llena.setValue(new UnaVez<>(hucha));
                    }
                });
    }

    /** {@code renunciar}: sacar de una hucha bloqueada perdiendo el premio. */
    void retirar(Dto.Cuenta hucha, long cantidad, boolean renunciar) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "retirar " + cantidad + " de " + hucha.id;
        accion(cliente.api().retirarHucha(familiaId, hucha.id, clave(operacion),
                new Dto.Cantidad(cantidad, renunciar ? Boolean.TRUE : null)), operacion, null);
    }

    void bloquear(Dto.Cuenta hucha, String hasta) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().bloquearHucha(familiaId, hucha.id, new Dto.Bloqueo(hasta)), c -> {
            if (c.bonificacionPrometida != null && c.bonificacionPrometida > 0) {
                mostrarMensaje(getApplication().getString(R.string.bloqueo_hecho, hucha.nombre,
                        Textos.dia(c.bloqueadaHasta), Textos.monedas(getApplication(), c.bonificacionPrometida)));
            }
        });
    }

    /** Cambia el nombre o la meta (null = no cambia). Sin cambios no se llama al servidor. */
    void editar(Dto.Cuenta hucha, String nombre, Long meta, String icono) {
        if (nombre == null && meta == null && icono == null) {
            return;
        }
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarHucha(familiaId, hucha.id, new Dto.CambiosHucha(nombre, meta, icono)), null);
    }

    void cerrar(Dto.Cuenta hucha) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cerrarHucha(familiaId, hucha.id), null);
    }
}
