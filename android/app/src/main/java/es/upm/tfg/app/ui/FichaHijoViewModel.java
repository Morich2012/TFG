package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Ficha de un hijo para los padres: sus tareas de hoy, su monedero con lo último que ha entrado y
 * salido, sus huchas, su nivel y su etapa, y cada mecánica con su estado (RF-25, RF-34). Desde aquí
 * los padres fijan la etapa o adelantan y desactivan mecánicas.
 */
public class FichaHijoViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final Dto.Progreso progreso;
        final List<Dto.MecanicaMiembro> mecanicas;
        /** null si no tiene paga. */
        final Dto.ReglaPaga paga;
        /** Sus huchas abiertas, para elegir adónde va la parte de ahorro de la paga. */
        final List<Dto.Cuenta> huchas;
        /** Sus tareas de hoy. */
        final List<Dto.Asignacion> tareasHoy;
        /** null mientras no ha llegado. */
        final Dto.Cuenta monedero;
        /** Lo último que ha entrado y salido de su monedero, lo más reciente primero. */
        final List<Dto.Movimiento> movimientos;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Progreso progreso, List<Dto.MecanicaMiembro> mecanicas, Dto.ReglaPaga paga,
                List<Dto.Cuenta> huchas, ErrorApi error) {
            this(cargando, progreso, mecanicas, paga, huchas, Collections.emptyList(), null, Collections.emptyList(),
                    error);
        }

        Estado(boolean cargando, Dto.Progreso progreso, List<Dto.MecanicaMiembro> mecanicas, Dto.ReglaPaga paga,
                List<Dto.Cuenta> huchas, List<Dto.Asignacion> tareasHoy, Dto.Cuenta monedero,
                List<Dto.Movimiento> movimientos, ErrorApi error) {
            this.tareasHoy = Collections.unmodifiableList(new ArrayList<>(tareasHoy));
            this.monedero = monedero;
            this.movimientos = Collections.unmodifiableList(new ArrayList<>(movimientos));
            this.cargando = cargando;
            this.progreso = progreso;
            this.mecanicas = Collections.unmodifiableList(new ArrayList<>(mecanicas));
            this.paga = paga;
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, progreso, mecanicas, paga, huchas, tareasHoy, monedero, movimientos, error);
        }

        String nombreHucha(Long id) {
            for (Dto.Cuenta c : huchas) {
                if (id != null && c.id == id) {
                    return c.nombre;
                }
            }
            return null;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, null, Collections.emptyList(), null, Collections.emptyList(), null));
    private final MutableLiveData<String> avatar = new MutableLiveData<>();
    private final MutableLiveData<UnaVez<Dto.CodigoAcceso>> codigo = new MutableLiveData<>();
    private long hijoId;
    /** Movimientos del monedero que enseña la ficha. */
    static final int MOVIMIENTOS = 4;

    public FichaHijoViewModel(@NonNull Application app) {
        super(app);
    }

    /** El hijo de la ficha; se fija al crear la pantalla. */
    void hijo(long id, String avatarInicial) {
        hijoId = id;
        if (avatar.getValue() == null) {
            avatar.setValue(avatarInicial);
        }
    }

    LiveData<String> avatar() {
        return avatar;
    }

    /** Código de vinculación recién generado, para enseñarlo una vez. */
    LiveData<UnaVez<Dto.CodigoAcceso>> codigo() {
        return codigo;
    }

    void generarCodigo() {
        cliente.enviar(cliente.api().generarCodigoVinculacion(familiaId, hijoId), new ClienteApi.Resultado<Dto.CodigoAcceso>() {
            @Override
            public void ok(Dto.CodigoAcceso c) {
                codigo.setValue(new UnaVez<>(c));
            }

            @Override
            public void error(ErrorApi e) {
                avisar(e);
            }
        });
    }

    void cambiarAvatar(String nuevo) {
        accion(cliente.api().editarMiembro(familiaId, hijoId, new Dto.CambioAvatar(nuevo)), m -> avatar.setValue(m.avatar));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Dto.Progreso[] progreso = {null};
        List<Dto.MecanicaMiembro> mecanicas = new ArrayList<>();
        Dto.ReglaPaga[] paga = {null};
        List<Dto.Cuenta> huchas = new ArrayList<>();
        List<Dto.Asignacion> tareasHoy = new ArrayList<>();
        Dto.Cuenta[] monedero = {null};
        List<Dto.Movimiento> movimientos = new ArrayList<>();
        // 6 = paga, cuentas, progreso, mecánicas, tareas de hoy y movimientos (estos, tras saber su monedero).
        Espera espera = new Espera(6, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, progreso[0], mecanicas, paga[0], huchas, tareasHoy, monedero[0],
                        movimientos, null));
            }
        });
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, null), new Recoger<>(espera, lista -> {
            for (Dto.Asignacion a : lista) {
                if (a.hijoId == hijoId) {
                    tareasHoy.add(a);
                }
            }
        }));
        cliente.enviar(cliente.api().obtenerPaga(familiaId, hijoId), new RecogerOpcional<>(espera, p -> paga[0] = p));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("HUCHA".equals(c.tipo) && c.titularId != null && c.titularId == hijoId) {
                    huchas.add(c);
                } else if ("MONEDERO".equals(c.tipo) && c.titularId != null && c.titularId == hijoId) {
                    monedero[0] = c;
                }
            }
            if (monedero[0] == null) {
                espera.ok(); // sin monedero no hay movimientos que pedir
            } else {
                cliente.enviar(cliente.api().listarMovimientos(familiaId, monedero[0].id, null, MOVIMIENTOS),
                        new Recoger<>(espera, p -> {
                            if (p.contenido != null) {
                                movimientos.addAll(p.contenido);
                            }
                        }));
            }
        }));
        cliente.enviar(cliente.api().obtenerProgreso(familiaId, hijoId), new Recoger<>(espera, p -> progreso[0] = p));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, hijoId), new Recoger<>(espera, mecanicas::addAll));
    }

    void configurarPaga(Dto.ReglaPaga regla) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().configurarPaga(familiaId, hijoId, regla), null);
    }

    void felicitar(String texto, Runnable enviada) {
        accion(cliente.api().felicitar(familiaId, hijoId, new Dto.NuevaFelicitacion(texto, null)), f -> enviada.run());
    }

    /** Da (positiva) o quita (negativa) monedas del monedero con un motivo. */
    void ajustar(long cantidad, String concepto) {
        String operacion = "ajuste";
        accion(cliente.api().ajusteManual(familiaId, clave(operacion), new Dto.Ajuste(hijoId, cantidad, concepto)),
                operacion, m -> mostrarMensaje(getApplication().getString(cantidad > 0 ? R.string.ajuste_dado
                        : R.string.ajuste_quitado, Textos.monedas(getApplication(), Math.abs(cantidad)))));
    }

    /** Quitar más de lo que tiene: el servidor dice «Faltan 80 monedas»; al adulto, de quién. */
    @Override
    protected ErrorApi explicar(String operacion, ErrorApi e) {
        if ("ajuste".equals(operacion) && "SALDO_INSUFICIENTE".equals(e.codigo())) {
            return new ErrorApi(e.codigo(), getApplication().getString(R.string.ajuste_sin_saldo,
                    String.valueOf(e.getMessage()).toLowerCase(java.util.Locale.ROOT)));
        }
        return e;
    }

    void darDeBaja(Runnable hecho) {
        accion(cliente.api().bajaMiembro(familiaId, hijoId), x -> hecho.run());
    }

    void quitarPaga() {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().quitarPaga(familiaId, hijoId), null);
    }

    /** null = etapa automática por edad y nivel. */
    void fijarEtapa(Integer etapa) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().fijarEtapa(familiaId, hijoId, new Dto.EtapaFijada(etapa)), null);
    }

    /** ajuste: ACTIVADA, DESACTIVADA o AUTOMATICA. */
    void ajustar(Dto.MecanicaMiembro m, String ajuste) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().ajustarMecanica(familiaId, hijoId, m.codigo, new Dto.AjusteMecanica(ajuste)), null);
    }
}
