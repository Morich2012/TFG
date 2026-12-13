package es.upm.tfg.app.ui;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.Cuestionarios;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Cuestionario de conocimientos (RF-44, CU-29): qué le toca al miembro de la sesión, las preguntas
 * de una en una con lo elegido hasta ahora, y los resultados (los suyos o, para un adulto, los de
 * toda la familia). La corrección la hace el servidor; la app no sabe qué opción es la buena.
 */
public class CuestionarioViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final Dto.Cuestionario cuestionario;
        final Cuestionarios.Turno turno;
        final List<Dto.IntentoResultado> resultados;
        final Map<Long, String> nombres;
        /** Pregunta que se enseña, o -1 si no está respondiendo. */
        final int pregunta;
        final ErrorApi error;

        Estado(boolean cargando, Dto.Cuestionario cuestionario, Cuestionarios.Turno turno,
                List<Dto.IntentoResultado> resultados, Map<Long, String> nombres, int pregunta, ErrorApi error) {
            this.cargando = cargando;
            this.cuestionario = cuestionario;
            this.turno = turno;
            this.resultados = Collections.unmodifiableList(new ArrayList<>(resultados));
            this.nombres = Collections.unmodifiableMap(new HashMap<>(nombres));
            this.pregunta = pregunta;
            this.error = error;
        }

        Estado con(boolean cargando, int pregunta, ErrorApi error) {
            return new Estado(cargando, cuestionario, turno, resultados, nombres, pregunta, error);
        }

        boolean respondiendo() {
            return pregunta >= 0 && cuestionario != null && turno != null && turno.momento != null;
        }
    }

    final boolean adulto;
    private final String codigo;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, null, null,
            Collections.emptyList(), Collections.emptyMap(), -1, null));
    private final MutableLiveData<UnaVez<Dto.IntentoResultado>> resultado = new MutableLiveData<>();
    /** Opción elegida en cada pregunta, o -1. Vive aquí para no perderla al girar el móvil. */
    private int[] elegidas = new int[0];

    public CuestionarioViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
        codigo = Cuestionarios.codigo(adulto);
    }

    LiveData<Estado> estado() {
        return estado;
    }

    /** El resultado de lo que se acaba de enviar, para enseñarlo una vez. */
    LiveData<UnaVez<Dto.IntentoResultado>> resultado() {
        return resultado;
    }

    @Override
    void cargar() {
        Estado actual = estado.getValue();
        estado.setValue(actual.con(true, actual.pregunta, null));
        Dto.Cuestionario[] cuestionario = {null};
        List<Dto.IntentoResultado> resultados = new ArrayList<>();
        Map<Long, String> nombres = new HashMap<>();
        Espera espera = new Espera(adulto ? 3 : 2, error -> {
            Estado e = estado.getValue();
            if (error != null) {
                estado.setValue(e.con(false, e.pregunta, error));
                return;
            }
            Cuestionarios.Turno turno = Cuestionarios.turno(resultados, miembroId, codigo, Instant.now());
            if (elegidas.length != cuestionario[0].preguntas.size()) {
                elegidas = new int[cuestionario[0].preguntas.size()];
                Arrays.fill(elegidas, -1);
            }
            int pregunta = turno.momento == null ? -1 : e.pregunta;
            estado.setValue(new Estado(false, cuestionario[0], turno, resultados, nombres, pregunta, null));
        });
        cliente.enviar(cliente.api().obtenerCuestionario(codigo), new Recoger<>(espera, c -> cuestionario[0] = c));
        cliente.enviar(cliente.api().resultadosCuestionarios(familiaId), new Recoger<>(espera, resultados::addAll));
        if (adulto) {
            cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
                for (Dto.Miembro m : miembros) {
                    nombres.put(m.id, m.nombre);
                }
            }));
        }
    }

    void empezar() {
        ir(0);
    }

    void ir(int pregunta) {
        Estado e = estado.getValue();
        estado.setValue(e.con(e.cargando, pregunta, null));
    }

    void elegir(int pregunta, int opcion) {
        if (pregunta >= 0 && pregunta < elegidas.length) {
            elegidas[pregunta] = opcion;
        }
    }

    int elegida(int pregunta) {
        return pregunta >= 0 && pregunta < elegidas.length ? elegidas[pregunta] : -1;
    }

    /** Envía las respuestas; antes, la vista ha comprobado que todas tienen opción. */
    void enviar() {
        Estado e = estado.getValue();
        if (!e.respondiendo()) {
            return;
        }
        List<Dto.Respuesta> respuestas = new ArrayList<>();
        for (int i = 0; i < e.cuestionario.preguntas.size(); i++) {
            respuestas.add(new Dto.Respuesta(e.cuestionario.preguntas.get(i).id, elegidas[i]));
        }
        String momento = e.turno.momento;
        estado.setValue(e.con(true, -1, null));
        accion(cliente.api().responderCuestionario(familiaId, miembroId,
                new Dto.IntentoPeticion(codigo, momento, respuestas)), r -> {
                    elegidas = new int[0];
                    resultado.setValue(new UnaVez<>(r));
                });
    }

    /** Primera pregunta sin responder, o -1 si están todas. */
    int sinResponder() {
        for (int i = 0; i < elegidas.length; i++) {
            if (elegidas[i] < 0) {
                return i;
            }
        }
        return -1;
    }
}
