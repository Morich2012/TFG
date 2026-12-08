package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Datos de la pantalla del adulto: las tareas que los hijos han entregado (estado HECHA) y los
 * monederos de cada hijo. Aprobar paga la recompensa en el servidor (RF-08).
 */
public class AdultoViewModel extends AndroidViewModel {

    /** Una fila con el nombre ya resuelto, para no buscarlo al pintar. */
    static final class Fila<T> {
        final T dato;
        final String nombreHijo;

        Fila(T dato, String nombreHijo) {
            this.dato = dato;
            this.nombreHijo = nombreHijo;
        }
    }

    static final class Estado {
        final boolean cargando;
        final List<Fila<Dto.Asignacion>> porRevisar;
        final List<Fila<Dto.Cuenta>> monederos;
        final ErrorApi error;

        Estado(boolean cargando, List<Fila<Dto.Asignacion>> porRevisar, List<Fila<Dto.Cuenta>> monederos, ErrorApi error) {
            this.cargando = cargando;
            this.porRevisar = Collections.unmodifiableList(new ArrayList<>(porRevisar));
            this.monederos = Collections.unmodifiableList(new ArrayList<>(monederos));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, porRevisar, monederos, error);
        }
    }

    private final ClienteApi cliente;
    private final long familiaId;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(
            new Estado(false, Collections.emptyList(), Collections.emptyList(), null));
    private final MutableLiveData<Aviso> aviso = new MutableLiveData<>();
    private final MutableLiveData<CodigoNuevo> codigo = new MutableLiveData<>();

    /** Código recién generado, que se muestra una sola vez en un diálogo. */
    static final class CodigoNuevo {
        final String nombreHijo;
        final Dto.CodigoAcceso codigo;
        private boolean mostrado;

        CodigoNuevo(String nombreHijo, Dto.CodigoAcceso codigo) {
            this.nombreHijo = nombreHijo;
            this.codigo = codigo;
        }

        boolean tomar() {
            boolean primera = !mostrado;
            mostrado = true;
            return primera;
        }
    }
    /**
     * Una Idempotency-Key por asignación aprobada. Si la respuesta se pierde y el adulto vuelve a
     * pulsar, se reenvía la misma clave y el servidor no paga dos veces.
     */
    private final Map<Long, String> claves = new HashMap<>();

    public AdultoViewModel(@NonNull Application app) {
        super(app);
        TfgApp tfg = (TfgApp) app;
        cliente = tfg.cliente();
        familiaId = tfg.almacen().sesion().familiaId;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    LiveData<Aviso> aviso() {
        return aviso;
    }

    LiveData<CodigoNuevo> codigo() {
        return codigo;
    }

    /** Pide al servidor un código de vinculación para el móvil del hijo titular del monedero. */
    void generarCodigo(Fila<Dto.Cuenta> hijo) {
        cliente.enviar(cliente.api().generarCodigoVinculacion(familiaId, hijo.dato.titularId),
                new ClienteApi.Resultado<Dto.CodigoAcceso>() {
                    @Override
                    public void ok(Dto.CodigoAcceso c) {
                        codigo.setValue(new CodigoNuevo(hijo.nombreHijo, c));
                    }

                    @Override
                    public void error(ErrorApi e) {
                        aviso.setValue(new Aviso(e));
                    }
                });
    }

    /** Da de alta a un hijo; el servidor le crea su monedero, que aparece al recargar. */
    void altaHijo(String nombre, Integer anioNacimiento) {
        cliente.enviar(cliente.api().altaHijo(familiaId, new Dto.AltaHijo(nombre, "avatar-1", anioNacimiento, true)),
                new ClienteApi.Resultado<Dto.Miembro>() {
                    @Override
                    public void ok(Dto.Miembro m) {
                        cargar();
                    }

                    @Override
                    public void error(ErrorApi e) {
                        aviso.setValue(new Aviso(e));
                    }
                });
    }

    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Map<Long, String> nombres = new HashMap<>();
        List<Dto.Cuenta> cuentas = new ArrayList<>();
        List<Dto.Asignacion> hechas = new ArrayList<>();
        Espera espera = new Espera(3, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
                return;
            }
            List<Fila<Dto.Asignacion>> porRevisar = new ArrayList<>();
            for (Dto.Asignacion a : hechas) {
                porRevisar.add(new Fila<>(a, nombre(nombres, a.hijoId)));
            }
            List<Fila<Dto.Cuenta>> monederos = new ArrayList<>();
            for (Dto.Cuenta c : cuentas) {
                if ("MONEDERO".equals(c.tipo) && c.titularId != null) {
                    monederos.add(new Fila<>(c, nombre(nombres, c.titularId)));
                }
            }
            estado.setValue(new Estado(false, porRevisar, monederos, null));
        });

        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, lista -> {
            for (Dto.Miembro m : lista) {
                nombres.put(m.id, m.nombre);
            }
        }));
        cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas::addAll));
        cliente.enviar(cliente.api().listarAsignaciones(familiaId, "HECHA"), new Recoger<>(espera, hechas::addAll));
    }

    void aprobar(Dto.Asignacion a) {
        revisar(a, new Dto.Revision("APROBADA", null), claves.computeIfAbsent(a.id, id -> UUID.randomUUID().toString()));
    }

    void devolver(Dto.Asignacion a, String motivo) {
        revisar(a, new Dto.Revision("RECHAZADA", motivo), UUID.randomUUID().toString());
    }

    private void revisar(Dto.Asignacion a, Dto.Revision revision, String clave) {
        estado.setValue(estado.getValue().conCarga(true, null));
        cliente.enviar(cliente.api().revisarTarea(familiaId, a.id, clave, revision), new ClienteApi.Resultado<Dto.Asignacion>() {
            @Override
            public void ok(Dto.Asignacion revisada) {
                claves.remove(a.id);
                cargar();
            }

            @Override
            public void error(ErrorApi e) {
                aviso.setValue(new Aviso(e));
                cargar();
            }
        });
    }

    private static String nombre(Map<Long, String> nombres, long id) {
        String n = nombres.get(id);
        return n != null ? n : "#" + id;
    }

    /** Guarda el resultado de una de las llamadas de {@link #cargar} y avisa a la espera. */
    private static final class Recoger<T> implements ClienteApi.Resultado<T> {
        private final Espera espera;
        private final java.util.function.Consumer<T> guardar;

        Recoger(Espera espera, java.util.function.Consumer<T> guardar) {
            this.espera = espera;
            this.guardar = guardar;
        }

        @Override
        public void ok(T valor) {
            guardar.accept(valor);
            espera.ok();
        }

        @Override
        public void error(ErrorApi e) {
            espera.error(e);
        }
    }
}
