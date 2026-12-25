package es.upm.tfg.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Préstamos entre hermanos (mecánica PRESTAMOS). El hijo pide prestado a un hermano, acepta o
 * rechaza lo que le piden y devuelve antes si quiere; un adulto aprueba los que ya están aceptados.
 */
public class PrestamosViewModel extends ModeloBase {

    static final class Estado {
        final boolean cargando;
        final List<Dto.Prestamo> prestamos;
        /** Hermanos a los que se puede pedir (para el hijo). */
        final List<Dto.Miembro> hermanos;
        final long saldo;
        final ErrorApi error;

        Estado(boolean cargando, List<Dto.Prestamo> prestamos, List<Dto.Miembro> hermanos, long saldo, ErrorApi error) {
            this.cargando = cargando;
            this.prestamos = Collections.unmodifiableList(new ArrayList<>(prestamos));
            this.hermanos = Collections.unmodifiableList(new ArrayList<>(hermanos));
            this.saldo = saldo;
            this.error = error;
        }

        Estado conCarga(boolean cargando, ErrorApi error) {
            return new Estado(cargando, prestamos, hermanos, saldo, error);
        }
    }

    final boolean adulto;
    final long yo;
    private final MutableLiveData<Estado> estado = new MutableLiveData<>(new Estado(false, Collections.emptyList(),
            Collections.emptyList(), 0, null));

    public PrestamosViewModel(@NonNull Application app) {
        super(app);
        adulto = ((TfgApp) app).almacen().sesion().esAdulto();
        yo = miembroId;
    }

    LiveData<Estado> estado() {
        return estado;
    }

    @Override
    void cargar() {
        estado.setValue(estado.getValue().conCarga(true, null));
        List<Dto.Prestamo> prestamos = new ArrayList<>();
        List<Dto.Miembro> hermanos = new ArrayList<>();
        long[] saldo = {0};
        Espera espera = new Espera(3, error -> estado.setValue(error != null ? estado.getValue().conCarga(false, error)
                : new Estado(false, prestamos, hermanos, saldo[0], null)));
        cliente.enviar(cliente.api().listarPrestamos(familiaId, null), new Recoger<>(espera, prestamos::addAll));
        cliente.enviar(cliente.api().listarMiembros(familiaId), new Recoger<>(espera, miembros -> {
            for (Dto.Miembro m : miembros) {
                if (!m.esAdulto() && m.id != miembroId) {
                    hermanos.add(m);
                }
            }
        }));
        if (adulto) {
            espera.ok();
        } else {
            cliente.enviar(cliente.api().listarCuentas(familiaId), new Recoger<>(espera, cuentas -> {
                for (Dto.Cuenta c : cuentas) {
                    if ("MONEDERO".equals(c.tipo)) {
                        saldo[0] = c.saldo;
                    }
                }
            }));
        }
    }

    void pedir(Dto.Miembro hermano, long cantidad, long intereses, int dias, String motivo) {
        estado.setValue(estado.getValue().conCarga(true, null));
        String fecha = LocalDate.now().plusDays(dias).toString();
        accion(cliente.api().pedirPrestamo(familiaId, new Dto.NuevoPrestamo(hermano.id, cantidad, intereses, fecha, motivo)),
                p -> mostrarMensaje(getApplication().getString(R.string.prestamo_pedido, hermano.nombre)));
    }

    void cambiar(Dto.Prestamo p, String nuevo) {
        estado.setValue(estado.getValue().conCarga(true, null));
        accion(cliente.api().cambiarEstadoPrestamo(familiaId, p.id, new Dto.EstadoPrestamo(nuevo)), r -> {
            if ("DEVUELTO".equals(nuevo)) {
                mostrarMensaje(getApplication().getString(R.string.prestamo_devuelto_msg,
                        Textos.monedas(getApplication(), r.aDevolver), r.prestamista));
            }
        });
    }
}
