package es.upm.tfg.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.databinding.ItemPendienteBinding;
import es.upm.tfg.app.ui.AdultoViewModel.Pendiente;

/** Lo pendiente en el inicio del adulto, cada cosa con su botón: aprobar, entregar o marcar pagado. */
class AdaptadorPendientes extends ListAdapter<Pendiente, AdaptadorPendientes.Vista> {

    interface Acciones {
        void aprobar(Dto.Asignacion a);

        void devolver(Dto.Asignacion a);

        void entregar(Dto.Compra c);

        void pagado(Dto.PagoPendiente p);

        void donacionEntregada(Dto.Donacion d, Dto.Miembro hijo);

        void adelanto(Dto.Adelanto a, boolean aprobado);

        void pagarServicio(Dto.Contrato c);

        void prestamo(Dto.Prestamo l, boolean aprobado);
    }

    private final Acciones acciones;

    AdaptadorPendientes(Acciones acciones) {
        super(new DiffUtil.ItemCallback<Pendiente>() {
            @Override
            public boolean areItemsTheSame(@NonNull Pendiente a, @NonNull Pendiente b) {
                return a.clave().equals(b.clave());
            }

            @Override
            public boolean areContentsTheSame(@NonNull Pendiente a, @NonNull Pendiente b) {
                return a.clave().equals(b.clave()) && a.hijo.nombre.equals(b.hijo.nombre);
            }
        });
        this.acciones = acciones;
    }

    @NonNull
    @Override
    public Vista onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Vista(ItemPendienteBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Vista v, int posicion) {
        Pendiente p = getItem(posicion);
        ItemPendienteBinding b = v.vista;
        Context c = b.getRoot().getContext();
        b.avatar.setImageResource(Avatares.dibujo(p.hijo.avatar));
        b.secundaria.setVisibility(View.GONE);
        if (p.tarea != null) {
            b.titulo.setText(p.tarea.titulo);
            b.detalle.setText(c.getString(R.string.tarea_de, p.hijo.nombre, Textos.monedas(c, p.tarea.recompensa)));
            b.principal.setText(R.string.aprobar);
            b.principal.setOnClickListener(x -> acciones.aprobar(p.tarea));
            b.secundaria.setText(R.string.devolver); // la vista se reutiliza: puede venir de un adelanto
            b.secundaria.setVisibility(View.VISIBLE);
            b.secundaria.setOnClickListener(x -> acciones.devolver(p.tarea));
        } else if (p.compra != null) {
            b.titulo.setText(p.compra.nombreRecompensa);
            b.detalle.setText(c.getString(R.string.pendiente_compra, p.hijo.nombre));
            b.principal.setText(R.string.entregar);
            b.principal.setOnClickListener(x -> acciones.entregar(p.compra));
        } else if (p.contrato != null) {
            b.titulo.setText(c.getString(R.string.pendiente_servicio, p.hijo.nombre, p.contrato.nombreServicio));
            b.detalle.setText(c.getString(R.string.pendiente_servicio_detalle, Textos.monedas(c, p.contrato.precio)));
            b.principal.setText(R.string.pagar);
            b.principal.setOnClickListener(x -> acciones.pagarServicio(p.contrato));
            b.secundaria.setVisibility(View.GONE);
        } else if (p.prestamo != null) {
            b.titulo.setText(c.getString(R.string.pendiente_prestamo, p.prestamo.prestamista, p.prestamo.prestatario,
                    Textos.monedas(c, p.prestamo.cantidad)));
            b.detalle.setText(c.getString(R.string.pendiente_prestamo_detalle, Textos.monedas(c, p.prestamo.aDevolver),
                    Textos.diaLargo(java.time.LocalDate.parse(p.prestamo.fechaDevolucion)), Textos.monedas(c, p.prestamo.intereses)));
            b.principal.setText(R.string.aprobar);
            b.principal.setOnClickListener(x -> acciones.prestamo(p.prestamo, true));
            b.secundaria.setText(R.string.rechazar);
            b.secundaria.setVisibility(View.VISIBLE);
            b.secundaria.setOnClickListener(x -> acciones.prestamo(p.prestamo, false));
        } else if (p.adelanto != null) {
            b.titulo.setText(c.getString(R.string.pendiente_adelanto, p.hijo.nombre, Textos.monedas(c, p.adelanto.cantidad)));
            b.detalle.setText(c.getString(R.string.pendiente_adelanto_detalle, Textos.monedas(c, p.adelanto.comision),
                    Textos.monedas(c, p.adelanto.aDevolver)));
            b.principal.setText(R.string.aprobar);
            b.principal.setOnClickListener(x -> acciones.adelanto(p.adelanto, true));
            b.secundaria.setText(R.string.rechazar);
            b.secundaria.setVisibility(View.VISIBLE);
            b.secundaria.setOnClickListener(x -> acciones.adelanto(p.adelanto, false));
        } else if (p.donacion != null) {
            b.titulo.setText(c.getString(R.string.pendiente_donacion, p.hijo.nombre, Finanzas.euros(p.donacion.importeCentimos)));
            b.detalle.setText(c.getString(R.string.pendiente_donacion_detalle, p.donacion.causa));
            b.principal.setText(R.string.entregada);
            b.principal.setOnClickListener(x -> acciones.donacionEntregada(p.donacion, p.hijo));
        } else {
            b.titulo.setText(c.getString(R.string.pendiente_pago, Finanzas.euros(p.pago.importeCentimos), p.hijo.nombre));
            b.detalle.setText("COMPRA".equals(p.pago.origen) ? R.string.origen_compra : R.string.origen_canje);
            b.principal.setText(R.string.ya_pagado);
            b.principal.setOnClickListener(x -> acciones.pagado(p.pago));
        }
        // Con lector de pantalla, el botón dice sobre qué actúa («Aprobar, Hacer la cama»).
        b.principal.setContentDescription(b.principal.getText() + ", " + b.titulo.getText());
        b.secundaria.setContentDescription(b.secundaria.getText() + ", " + b.titulo.getText());
    }

    static final class Vista extends RecyclerView.ViewHolder {
        final ItemPendienteBinding vista;

        Vista(ItemPendienteBinding vista) {
            super(vista.getRoot());
            this.vista = vista;
        }
    }
}
