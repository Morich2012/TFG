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
import es.upm.tfg.app.datos.Retos;

/**
 * Retos semanales (RF-24). El hijo ve los suyos y acepta los propuestos; el adulto ve los de la
 * familia (o los de un hijo, desde su ficha), los propone y retira los que aún no se han aceptado.
 */
public class RetosViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Reto> retos;
        /** Solo para el adulto: a quién proponer y en qué categorías. */
        final List<Dto.Miembro> hijos;
        final List<Dto.Categoria> categorias;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Reto> retos, List<Dto.Miembro> hijos, List<Dto.Categoria> categorias,
                ErrorApi error) {
            this.cargando = cargando;
            this.retos = Collections.unmodifiableList(new ArrayList<>(retos));
            this.hijos = Collections.unmodifiableList(new ArrayList<>(hijos));
            this.categorias = Collections.unmodifiableList(new ArrayList<>(categorias));
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, retos, hijos, categorias, error);
        }

        String nombre(long hijoId) {
            for (Dto.Miembro m : hijos) {
                if (m.id == hijoId) {
                    return m.nombre;
                }
            }
            return null;
        }
    }

    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false,
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null));
    private boolean adulto;
    private Long hijo;

    public RetosViewModel(@NonNull Application app) {
        super(app);
    }

    /** Quién mira y, si es un adulto desde la ficha de un hijo, de qué hijo. */
    void configurar(boolean adulto, Long hijo) {
        this.adulto = adulto;
        this.hijo = hijo;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Reto> retos = new ArrayList<>();
        List<Dto.Miembro> hijos = new ArrayList<>();
        List<Dto.Categoria> categorias = new ArrayList<>();
        Espera espera = new Espera(adulto ? 3 : 1, error -> {
            if (error != null) {
                estado.setValue(estado.getValue().conCarga(false, error));
            } else {
                estado.setValue(new Estado(false, Retos.ordenar(retos), hijos, categorias, null));
            }
        });
        cliente.enviar(cliente.api().listarRetos(familiaId, hijo), new Recoger<>(espera, retos::addAll));
        if (adulto) {
            cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, lista -> {
                for (Dto.Miembro m : lista) {
                    if ("HIJO".equals(m.rol) && (hijo == null || m.id == hijo)) {
                        hijos.add(m);
                    }
                }
            }));
            cliente.enviar(cliente.api().listarCategorias(familiaId), new Recoger<>(espera, categorias::addAll));
        }
    }

    void proponer(Dto.NuevoReto reto) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().proponerReto(familiaId, reto), null);
    }

    void aceptar(Dto.Reto r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().aceptarReto(familiaId, r.id), null);
    }

    void retirar(Dto.Reto r) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().retirarReto(familiaId, r.id), null);
    }
}
