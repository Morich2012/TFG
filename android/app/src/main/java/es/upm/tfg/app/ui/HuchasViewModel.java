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
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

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
        final ErrorApi error;

        Estado(boolean cargando, long saldo, List<Dto.Cuenta> huchas, Dto.ReglaInteres interes, boolean puedeBloquear,
                int bloqueoPbSemanal, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.interes = interes;
            this.puedeBloquear = puedeBloquear;
            this.bloqueoPbSemanal = bloqueoPbSemanal;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, huchas, interes, puedeBloquear, bloqueoPbSemanal, error);
        }

        boolean hayInteres() {
            return interes != null && Boolean.TRUE.equals(interes.activa);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, 0, Collections.emptyList(), null, false, 0, null));

    public HuchasViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        long[] saldo = {0};
        List<Dto.Cuenta> huchas = new ArrayList<>();
        Dto.ReglaInteres[] interes = {null};
        boolean[] puedeBloquear = {false};
        int[] pb = {0};
        Espera espera = new Espera(4, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, saldo[0], huchas, interes[0], puedeBloquear[0], pb[0], null));
            }
        });
        cliente.enviar(cliente.api().listarMecanicas(familiaId, miembroId), new Recoger<>(espera, lista -> {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(lista, "HUCHA_BLOQUEADA");
            puedeBloquear[0] = m != null && m.desbloqueada();
        }));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> pb[0] = f.bloqueoPbSemanal));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    huchas.add(c);
                }
            }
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

    void crear(String nombre, long meta) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearHucha(familiaId, new Dto.NuevaHucha(nombre, meta)), null);
    }

    void aportar(Dto.Cuenta hucha, long cantidad) {
        estado.setValue(estado.getValue().conCarga(true, null));
        long antes = hucha.saldo;
        String operacion = "aportar " + cantidad + " a " + hucha.id;
        accion(cliente.api().aportarHucha(familiaId, hucha.id, clave(operacion), new Dto.Cantidad(cantidad)), operacion,
                m -> {
                    if (hucha.meta != null && antes < hucha.meta && antes + cantidad >= hucha.meta) {
                        mostrarMensaje(getApplication().getString(R.string.meta_cumplida, hucha.nombre));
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
    void editar(Dto.Cuenta hucha, String nombre, Long meta) {
        if (nombre == null && meta == null) {
            return;
        }
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarHucha(familiaId, hucha.id, new Dto.CambiosHucha(nombre, meta)), null);
    }

    void cerrar(Dto.Cuenta hucha) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cerrarHucha(familiaId, hucha.id), null);
    }
}
