package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collections;
import java.util.List;

import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Adornos del hijo (RF-42): los carga para Yo y Personalizar, y equipa o quita uno. */
public class PersonalizarViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Adorno> adornos;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Adorno> adornos, ErrorApi error) {
            this.cargando = cargando;
            this.adornos = adornos;
            this.error = error;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, Collections.emptyList(), null));

    public PersonalizarViewModel(@NonNull Application app) {
        super(app);
        estado.setValue(recordado(estado.getValue()));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(new Estado(true, estado.getValue().adornos, null));
        cliente.enviar(cliente.api().listarAdornos(familiaId, miembroId), new ClienteApi.Resultado<>() {
            @Override
            public void ok(List<Dto.Adorno> lista) {
                Estado listo = new Estado(false, lista, null);
                recordar(listo);
                estado.setValue(listo);
            }

            @Override
            public void error(ErrorApi e) {
                estado.setValue(new Estado(false, estado.getValue().adornos, e));
            }
        });
    }

    /** Pone ({@code codigo}) o quita (null) el adorno de un tipo y deja el resto como está. */
    void equipar(String tipo, String codigo) {
        Dto.Apariencia nueva = Adornos.con(Adornos.equipada(estado.getValue().adornos), tipo, codigo);
        accion(cliente.api().cambiarApariencia(familiaId, miembroId, nueva), null);
    }
}
