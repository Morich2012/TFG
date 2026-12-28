package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Enviar monedas a un hermano (RF-13): a quién se puede enviar y cuánto hay en el monedero. */
public class TransferirViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final long saldo;
        final List<Dto.Miembro> hermanos;
        final ErrorApi error;

        Estado(boolean cargando, long saldo, List<Dto.Miembro> hermanos, ErrorApi error) {
            this.cargando = cargando;
            this.saldo = saldo;
            this.hermanos = Collections.unmodifiableList(new ArrayList<>(hermanos));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, saldo, hermanos, error);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, 0, Collections.emptyList(), null));

    public TransferirViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        long[] saldo = {0};
        List<Dto.Miembro> hermanos = new ArrayList<>();
        Espera espera = new Espera(2, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, saldo[0], hermanos, null));
            }
        });
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo)) {
                    saldo[0] = c.saldo;
                }
            }
        }));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                if ("HIJO".equals(m.rol) && m.id != miembroId) {
                    hermanos.add(m);
                }
            }
        }));
    }

    /** Con Idempotency-Key: si se corta la conexión y se reintenta, no se envía dos veces. */
    void enviar(Dto.Miembro hermano, long cantidad, String concepto) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "transferir " + cantidad + " a " + hermano.id + ": " + concepto;
        accion(cliente.api().transferir(familiaId, clave(operacion), new Dto.Transferencia(hermano.id, cantidad, concepto)),
                operacion, m -> {
                    Sonidos.bellotas(getApplication(), cantidad);
                    mostrarMensaje(getApplication().getString(R.string.transferencia_hecha,
                            Textos.monedas(getApplication(), cantidad), hermano.nombre));
                });
    }
}
