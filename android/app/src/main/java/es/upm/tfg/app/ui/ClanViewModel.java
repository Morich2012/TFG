package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * El Clan: el muro de la familia (mensajes, reacciones y avisos) y la megahucha común. Todos
 * escriben y reaccionan; los hijos aportan a la megahucha; los adultos la crean, la cambian, la usan
 * y pueden borrar cualquier mensaje.
 */
public class ClanViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.MensajeMuro> muro;
        /** null hasta que llega. */
        final Dto.Megahucha megahucha;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.MensajeMuro> muro, Dto.Megahucha megahucha, ErrorApi error) {
            this.cargando = cargando;
            this.muro = Collections.unmodifiableList(new ArrayList<>(muro));
            this.megahucha = megahucha;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, muro, megahucha, error);
        }
    }

    final boolean adulto;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, Collections.emptyList(), null, null));

    public ClanViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
        estado.setValue(recordado(estado.getValue()));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    long miembroId() {
        return miembroId;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.MensajeMuro> muro = new ArrayList<>();
        Dto.Megahucha[] mega = {null};
        Espera espera = new Espera(2, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
                return;
            }
            Estado listo = new Estado(false, muro, mega[0], null);
            recordar(listo);
            estado.setValue(listo);
        });
        cliente.enviar(cliente.api().listarMuro(familiaId), new Recoger<>(espera, muro::addAll));
        cliente.enviar(cliente.api().obtenerMegahucha(familiaId), new Recoger<>(espera, m -> mega[0] = m));
    }

    void escribir(String texto, Runnable alEnviar) {
        accion(cliente.api().escribirMuro(familiaId, new Dto.NuevoMensajeMuro(texto)), m -> alEnviar.run());
    }

    void borrar(Dto.MensajeMuro m) {
        accion(cliente.api().borrarMensajeMuro(familiaId, m.id), null);
    }

    /** Pone la reacción; si ya era la suya, la quita. */
    void reaccionar(Dto.MensajeMuro m, String emoji) {
        if (emoji.equals(m.miReaccion)) {
            accion(cliente.api().quitarReaccionMuro(familiaId, m.id, miembroId), null);
        } else {
            accion(cliente.api().reaccionarMuro(familiaId, m.id, miembroId, new Dto.ReaccionMuro(emoji)), null);
        }
    }

    void configurar(String nombre, long meta) {
        accion(cliente.api().configurarMegahucha(familiaId, new Dto.ConfigMegahucha(nombre, meta)), null);
    }

    void aportar(long cantidad, java.util.function.Consumer<Dto.Megahucha> alTerminar) {
        String operacion = "aportar megahucha " + cantidad;
        accion(cliente.api().aportarMegahucha(familiaId, clave(operacion), new Dto.AportacionMegahucha(cantidad)),
                operacion, m -> {
                    Sonidos.bellotas(getApplication(), cantidad);
                    alTerminar.accept(m);
                });
    }

    void usar() {
        String operacion = "usar megahucha";
        accion(cliente.api().usarMegahucha(familiaId, clave(operacion)), operacion, null);
    }
}
