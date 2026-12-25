package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.CosteCompra;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Mis servicios (mecánica SERVICIOS). El hijo ve lo que ofrece y lo que le han contratado; un
 * adulto, lo que ofrecen todos sus hijos para contratarlo y pagarlo cuando esté hecho.
 */
public class ServiciosViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Servicio> servicios;
        final List<Dto.Contrato> contratos;
        /** Nombre de cada hijo, por id (para el adulto). */
        final Map<Long, String> nombres;
        /** La tarea que más le aprueban al hijo, para ayudarle a poner precio; null si no hay. */
        final CosteCompra.Tarea tarea;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Servicio> servicios, List<Dto.Contrato> contratos, Map<Long, String> nombres,
                CosteCompra.Tarea tarea, ErrorApi error) {
            this.cargando = cargando;
            this.servicios = Collections.unmodifiableList(new ArrayList<>(servicios));
            this.contratos = Collections.unmodifiableList(new ArrayList<>(contratos));
            this.nombres = Collections.unmodifiableMap(new HashMap<>(nombres));
            this.tarea = tarea;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, servicios, contratos, nombres, tarea, error);
        }

        String nombre(long hijoId) {
            String n = nombres.get(hijoId);
            return n == null ? "" : n;
        }
    }

    final boolean adulto;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, Collections.emptyList(),
            Collections.emptyList(), Collections.emptyMap(), null, null));

    public ServiciosViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Servicio> servicios = new ArrayList<>();
        List<Dto.Contrato> contratos = new ArrayList<>();
        Map<Long, String> nombres = new HashMap<>();
        List<Dto.Asignacion> aprobadas = new ArrayList<>();
        Espera espera = new Espera(4, error -> estado.setValue(error != null ? estado.getValue().conCarga(false, error)
                : new Estado(false, servicios, contratos, nombres, adulto ? null : CosteCompra.tareaHabitual(aprobadas),
                        null)));
        cliente.enviar(cliente.api().listarServicios(familiaId), new Recoger<>(espera, servicios::addAll));
        cliente.enviar(cliente.api().listarContratos(familiaId, null), new Recoger<>(espera, contratos::addAll));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                nombres.put(m.id, m.nombre);
            }
        }));
        if (adulto) {
            espera.ok();
        } else {
            cliente.enviar(cliente.api().listarAsignaciones(familiaId, "APROBADA"), new Recoger<>(espera, aprobadas::addAll));
        }
    }

    void ofrecer(String nombre, String descripcion, long precio) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().ofrecerServicio(familiaId, new Dto.NuevoServicio(nombre, descripcion, precio)),
                s -> mostrarMensaje(getApplication().getString(R.string.servicio_publicado, s.nombre)));
    }

    void retirar(Dto.Servicio s) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().retirarServicio(familiaId, s.id), null);
    }

    void contratar(Dto.Servicio s) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().contratarServicio(familiaId, s.id), null);
    }

    /** HECHO (el hijo), PAGADO o CANCELADO (el adulto). */
    void cambiar(Dto.Contrato c, String nuevo) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cambiarEstadoContrato(familiaId, c.id, new Dto.EstadoContrato(nuevo)), x -> {
            if ("PAGADO".equals(nuevo)) {
                mostrarMensaje(getApplication().getString(R.string.servicio_pagado_adulto, c.nombreServicio,
                        Textos.monedas(getApplication(), c.precio)));
            }
        });
    }
}
