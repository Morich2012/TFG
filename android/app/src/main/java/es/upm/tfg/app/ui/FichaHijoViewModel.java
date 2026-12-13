package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Ficha de un hijo para los padres: su nivel y su etapa, y cada mecánica con su estado (RF-25,
 * RF-34). Desde aquí los padres fijan la etapa o adelantan y desactivan mecánicas.
 */
public class FichaHijoViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final Dto.Progreso progreso;
        final List<Dto.MecanicaMiembro> mecanicas;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Progreso progreso, List<Dto.MecanicaMiembro> mecanicas, ErrorApi error) {
            this.cargando = cargando;
            this.progreso = progreso;
            this.mecanicas = Collections.unmodifiableList(new ArrayList<>(mecanicas));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, progreso, mecanicas, error);
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, null, Collections.emptyList(), null));
    private long hijoId;

    public FichaHijoViewModel(@NonNull Application app) {
        super(app);
    }

    /** El hijo de la ficha; se fija al crear la pantalla. */
    void hijo(long id) {
        hijoId = id;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Dto.Progreso[] progreso = {null};
        List<Dto.MecanicaMiembro> mecanicas = new ArrayList<>();
        Espera espera = new Espera(2, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, progreso[0], mecanicas, null));
            }
        });
        cliente.enviar(cliente.api().obtenerProgreso(familiaId, hijoId), new Recoger<>(espera, p -> progreso[0] = p));
        cliente.enviar(cliente.api().listarMecanicas(familiaId, hijoId), new Recoger<>(espera, mecanicas::addAll));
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
