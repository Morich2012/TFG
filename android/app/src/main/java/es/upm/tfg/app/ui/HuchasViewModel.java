package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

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
        final ErrorApi error;

        Estado(boolean cargando, long saldo, List<Dto.Cuenta> huchas, Dto.ReglaInteres interes, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.huchas = Collections.unmodifiableList(new ArrayList<>(huchas));
            this.interes = interes;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, huchas, interes, error);
        }

        boolean hayInteres() {
            return interes != null && Boolean.TRUE.equals(interes.activa);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, 0, Collections.emptyList(), null, null));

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
        Espera espera = new Espera(2, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, saldo[0], huchas, interes[0], null));
            }
        });
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                } else if ("HUCHA".equals(c.tipo)) {
                    huchas.add(c);
                }
            }
        }));
        cliente.enviar(cliente.api().obtenerInteres(familiaId), new es.upm.tfg.app.datos.ClienteApi.Resultado<Dto.ReglaInteres>() {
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
        accion(cliente.api().aportarHucha(familiaId, hucha.id, UUID.randomUUID().toString(), new Dto.Cantidad(cantidad)),
                m -> {
                    if (hucha.meta != null && antes < hucha.meta && antes + cantidad >= hucha.meta) {
                        mostrarMensaje(getApplication().getString(es.upm.tfg.app.R.string.meta_cumplida, hucha.nombre));
                    }
                });
    }

    void retirar(Dto.Cuenta hucha, long cantidad) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().retirarHucha(familiaId, hucha.id, UUID.randomUUID().toString(), new Dto.Cantidad(cantidad)),
                null);
    }

    void cerrar(Dto.Cuenta hucha) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cerrarHucha(familiaId, hucha.id), null);
    }
}
