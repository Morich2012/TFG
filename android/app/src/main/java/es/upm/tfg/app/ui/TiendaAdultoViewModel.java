package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Tienda y ahorro vistos por el adulto: compras por entregar, euros que debe, recompensas a la
 * venta (RF-14, RF-15, RF-36) y la regla de interés de las huchas (RF-19).
 */
public class TiendaAdultoViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final Map<Long, String> nombres;
        final List<Dto.Compra> porEntregar;
        final List<Dto.PagoPendiente> pagos;
        final List<Dto.Recompensa> recompensas;
        final List<Dto.Categoria> categorias;
        final List<Dto.PlantillaRecompensa> plantillas;
        final Dto.ReglaInteres interes;
        /** null si la familia no tiene regla de inflación. */
        final Dto.ReglaInflacion inflacion;
        final int monedasPorEuro;
        /** Premio semanal de las huchas bloqueadas, en puntos básicos (RF-20). */
        final int bloqueoPbSemanal;
        /** Días que espera un deseo de la lista de los hijos (LISTA_DESEOS). */
        final int diasEsperaDeseos;
        /** Bellotas que pagan los padres por cada logro de un hijo (0 = ninguna). */
        final int bellotasPorLogro;
        /** Si ya llegaron datos de verdad (de esta carga o de la última vez). */
        final boolean cargado;
        final ErrorApi error;

        Estado(boolean cargando, Map<Long, String> nombres, List<Dto.Compra> porEntregar, List<Dto.PagoPendiente> pagos,
                List<Dto.Recompensa> recompensas, List<Dto.Categoria> categorias,
                List<Dto.PlantillaRecompensa> plantillas, Dto.ReglaInteres interes, Dto.ReglaInflacion inflacion,
                int monedasPorEuro, int bloqueoPbSemanal, int diasEsperaDeseos, ErrorApi error) {
            this(cargando, nombres, porEntregar, pagos, recompensas, categorias, plantillas, interes, inflacion,
                    monedasPorEuro, bloqueoPbSemanal, diasEsperaDeseos, 0, false, error);
        }

        Estado(boolean cargando, Map<Long, String> nombres, List<Dto.Compra> porEntregar, List<Dto.PagoPendiente> pagos,
                List<Dto.Recompensa> recompensas, List<Dto.Categoria> categorias,
                List<Dto.PlantillaRecompensa> plantillas, Dto.ReglaInteres interes, Dto.ReglaInflacion inflacion,
                int monedasPorEuro, int bloqueoPbSemanal, int diasEsperaDeseos, int bellotasPorLogro, boolean cargado,
                ErrorApi error) {
            this.cargado = cargado;
            this.bellotasPorLogro = bellotasPorLogro;
            this.diasEsperaDeseos = diasEsperaDeseos;
            this.cargando = cargando;
            this.nombres = Collections.unmodifiableMap(new HashMap<>(nombres));
            this.porEntregar = Collections.unmodifiableList(new ArrayList<>(porEntregar));
            this.pagos = Collections.unmodifiableList(new ArrayList<>(pagos));
            this.recompensas = Collections.unmodifiableList(new ArrayList<>(recompensas));
            this.categorias = Collections.unmodifiableList(new ArrayList<>(categorias));
            this.plantillas = Collections.unmodifiableList(new ArrayList<>(plantillas));
            this.interes = interes;
            this.inflacion = inflacion;
            this.monedasPorEuro = monedasPorEuro;
            this.bloqueoPbSemanal = bloqueoPbSemanal;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, nombres, porEntregar, pagos, recompensas, categorias, plantillas, interes,
                    inflacion, monedasPorEuro, bloqueoPbSemanal, diasEsperaDeseos, bellotasPorLogro, cargado, error);
        }

        String nombre(long id) {
            String n = nombres.get(id);
            return n != null ? n : "#" + id;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, Collections.emptyMap(),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
            Collections.emptyList(), null, null, 10, 0, 2, null));

    public TiendaAdultoViewModel(@NonNull Application app) {
        super(app);
        // Al volver a la pestaña se ve lo de la última vez mientras recarga, no una pantalla vacía.
        estado.setValue(recordado(estado.getValue()));
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        Map<Long, String> nombres = new HashMap<>();
        List<Dto.Compra> compras = new ArrayList<>();
        List<Dto.PagoPendiente> pagos = new ArrayList<>();
        List<Dto.Recompensa> recompensas = new ArrayList<>();
        List<Dto.Categoria> categorias = new ArrayList<>();
        List<Dto.PlantillaRecompensa> plantillas = new ArrayList<>();
        Dto.ReglaInteres[] interes = {null};
        Dto.ReglaInflacion[] inflacion = {null};
        int[] cambio = {10, 0, 2, 0};
        Espera espera = new Espera(9, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                Estado listo = new Estado(false, nombres, compras, pagos, recompensas, categorias, plantillas,
                        interes[0], inflacion[0], cambio[0], cambio[1], cambio[2], cambio[3], true, null);
                recordar(listo);
                estado.setValue(listo);
            }
        });
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, lista -> {
            for (Dto.Miembro m : lista) {
                nombres.put(m.id, m.nombre);
            }
        }));
        cliente.enviar(cliente.api().listarCompras(familiaId, "PEDIDA"), new Recoger<>(espera, compras::addAll));
        cliente.enviar(cliente.api().listarPagosPendientes(familiaId), new Recoger<>(espera, pagos::addAll));
        cliente.enviar(cliente.api().listarRecompensas(familiaId), new Recoger<>(espera, recompensas::addAll));
        cliente.enviar(cliente.api().listarCategorias(familiaId), new Recoger<>(espera, categorias::addAll));
        cliente.enviar(cliente.api().listarPlantillasRecompensa(familiaId), new Recoger<>(espera, plantillas::addAll));
        cliente.enviar(cliente.api().obtenerFamilia(familiaId), new Recoger<>(espera, f -> {
            cambio[0] = f.monedasPorEuro;
            cambio[1] = f.bloqueoPbSemanal;
            cambio[2] = f.diasEsperaDeseos;
            cambio[3] = f.bellotasPorLogro;
        }));
        cliente.enviar(cliente.api().obtenerInflacion(familiaId), new RecogerOpcional<>(espera, r -> inflacion[0] = r));
        cliente.enviar(cliente.api().obtenerInteres(familiaId), new ClienteApi.Resultado<Dto.ReglaInteres>() {
            @Override
            public void ok(Dto.ReglaInteres r) {
                interes[0] = r;
                espera.ok();
            }

            @Override
            public void error(ErrorApi e) {
                if ("NO_ENCONTRADO".equals(e.codigo())) {
                    espera.ok(); // aún no hay regla de interés
                } else {
                    espera.error(e);
                }
            }
        });
    }

    void entregar(Dto.Compra c) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().entregarCompra(familiaId, c.id), null);
    }

    void cancelar(Dto.Compra c) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cancelarCompra(familiaId, c.id), null);
    }

    void marcarPagado(Dto.PagoPendiente p) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().marcarPagado(familiaId, p.id), null);
    }

    // ---- Mis plantillas (V28)

    void crearPlantilla(Dto.NuevaPlantillaRecompensa p) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearPlantillaRecompensa(familiaId, p), null);
    }

    void editarPlantilla(long id, Dto.CambiosPlantilla c) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarPlantillaRecompensa(familiaId, id, c), null);
    }

    void quitarPlantilla(long id) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().quitarPlantillaRecompensa(familiaId, id), null);
    }

    void crearRecompensa(Dto.NuevaRecompensa r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().crearRecompensa(familiaId, r), null);
    }

    /** Sin cambios no se llama al servidor (PATCH exige al menos un campo). */
    void editarRecompensa(Dto.Recompensa r, Dto.CambiosRecompensa cambios) {
        if (cambios.nombre == null && cambios.tipo == null && cambios.categoriaId == null && cambios.precio == null
                && cambios.icono == null) {
            return;
        }
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarRecompensa(familiaId, r.id, cambios), null);
    }

    void archivar(Dto.Recompensa r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().archivarRecompensa(familiaId, r.id), null);
    }

    void configurarInflacion(Dto.ReglaInflacion regla) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().configurarInflacion(familiaId, regla), null);
    }

    void configurarBloqueo(int pbSemanal) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarFamilia(familiaId, new Dto.CambiosFamilia(pbSemanal)), null);
    }

    void configurarEsperaDeseos(int dias) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarFamilia(familiaId, new Dto.CambiosFamilia(null, dias)), null);
    }

    void configurarBellotasPorLogro(int bellotas) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().editarFamilia(familiaId, new Dto.CambiosFamilia(null, null, bellotas)), null);
    }

    void configurarInteres(Dto.ReglaInteres regla) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().configurarInteres(familiaId, regla), null);
    }
}
