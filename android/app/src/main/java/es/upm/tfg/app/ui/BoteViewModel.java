package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * El bote común (mecánica ESTADO_FAMILIAR). Toda la familia ve cuánto hay y quién ha aportado; un
 * adulto fija el porcentaje que se retiene de cada tarea y decide cuándo se gasta.
 */
public class BoteViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        /** null hasta la primera carga. */
        final Dto.Bote bote;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Bote bote, ErrorApi error) {
            this.cargando = cargando;
            this.bote = bote;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, bote, error);
        }
    }

    final boolean adulto;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null, null));

    public BoteViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        cliente.enviar(cliente.api().obtenerBote(familiaId), new ClienteApi.Resultado<Dto.Bote>() {
            @Override
            public void ok(Dto.Bote b) {
                estado.setValue(new Estado(false, b, null));
            }

            @Override
            public void error(ErrorApi e) {
                estado.setValue(estado.getValue().conCarga(false, e));
            }
        });
    }

    void configurar(String nombre, int porcentaje, Long meta) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().configurarBote(familiaId, new Dto.ConfigBote(nombre, porcentaje, meta)),
                b -> mostrarMensaje(getApplication().getString(porcentaje == 0 ? R.string.bote_sin_impuesto
                        : R.string.bote_guardado, porcentaje)));
    }

    void gastar(long importe, String concepto) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String operacion = "gastar bote " + importe + " " + concepto;
        accion(cliente.api().gastarBote(familiaId, clave(operacion), new Dto.GastoBote(importe, concepto)), operacion,
                b -> mostrarMensaje(getApplication().getString(R.string.bote_gastado, concepto,
                        Textos.monedas(getApplication(), importe))));
    }
}
