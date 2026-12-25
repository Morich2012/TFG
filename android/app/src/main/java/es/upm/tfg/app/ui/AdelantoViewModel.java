package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Adelanto de paga del hijo: su paga y el adelanto que tenga abierto (pedido o sin devolver). */
public class AdelantoViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        /** null si no tiene paga activa. */
        final Dto.ReglaPaga paga;
        /** El pedido o aprobado sin devolver, o null. */
        final Dto.Adelanto abierto;
        final ErrorApi error;

        Estado(boolean cargando, Dto.ReglaPaga paga, Dto.Adelanto abierto, ErrorApi error) {
            this.cargando = cargando;
            this.paga = paga;
            this.abierto = abierto;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, paga, abierto, error);
        }

        boolean hayPaga() {
            return paga != null && Boolean.TRUE.equals(paga.activa);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null, null, null));

    public AdelantoViewModel(@NonNull Application app) {
        super(app);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Dto.ReglaPaga[] paga = {null};
        Dto.Adelanto[] abierto = {null};
        Espera espera = new Espera(3, error -> estado.setValue(error != null
                ? estado.getValue().conCarga(false, error) : new Estado(false, paga[0], abierto[0], null)));
        cliente.enviar(cliente.api().obtenerPaga(familiaId, miembroId), new RecogerOpcional<>(espera, p -> paga[0] = p));
        for (String e : new String[] {"PEDIDO", "APROBADO"}) {
            cliente.enviar(cliente.api().listarAdelantos(familiaId, e), new Recoger<>(espera, lista -> {
                if (!lista.isEmpty()) {
                    abierto[0] = lista.get(0);
                }
            }));
        }
    }

    void pedir(long cantidad) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().pedirAdelanto(familiaId, new Dto.Cantidad(cantidad)),
                a -> mostrarMensaje(getApplication().getString(R.string.adelanto_pedido)));
    }
}
