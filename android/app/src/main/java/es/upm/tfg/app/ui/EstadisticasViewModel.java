package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/** Estadísticas de un hijo (RF-26) agrupadas por días, semanas o meses. */
public class EstadisticasViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final Dto.Estadisticas datos;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Estadisticas datos, ErrorApi error) {
            this.cargando = cargando;
            this.datos = datos;
            this.error = error;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null, null));
    private long hijoId;
    private String agrupacion = "SEMANA";

    public EstadisticasViewModel(@NonNull Application app) {
        super(app);
        hijoId = miembroId;
    }

    void hijo(long id) {
        hijoId = id;
    }

    String agrupacion() {
        return agrupacion;
    }

    /** DIA, SEMANA o MES. */
    void agrupar(String a) {
        if (!a.equals(agrupacion)) {
            agrupacion = a;
            cargar();
        }
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        Dto.Estadisticas antes = estado.getValue().datos;
        estado.setValue(new Estado(true, antes, null));
        cliente.enviar(cliente.api().estadisticasMiembro(familiaId, hijoId, agrupacion),
                new es.upm.tfg.app.datos.ClienteApi.Resultado<Dto.Estadisticas>() {
                    @Override
                    public void ok(Dto.Estadisticas d) {
                        estado.setValue(new Estado(false, d, null));
                    }

                    @Override
                    public void error(ErrorApi e) {
                        estado.setValue(new Estado(false, antes, e));
                    }
                });
    }
}
