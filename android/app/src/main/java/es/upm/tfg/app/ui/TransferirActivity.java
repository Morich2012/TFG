package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityTransferirBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Enviar monedas a un hermano (RF-13). El concepto es obligatorio: decir para qué es un pago es
 * lo primero que se aprende de una transferencia. Antes de enviar se confirma, porque no hay vuelta
 * atrás (solo un adulto puede corregir un movimiento).
 *
 * <p>Pensada para niños: cada hermano es un chip con su avatar, hay cantidades rápidas e ideas de
 * concepto, y la ardilla dice cómo quedaría el monedero mientras escribe la cantidad.
 */
public class TransferirActivity extends AppCompatActivity {

    private ActivityTransferirBinding vista;
    private TransferirViewModel modelo;
    /** Hermanos pintados ahora (para no rehacer los chips en cada recarga) y el elegido. */
    private final List<Long> pintados = new ArrayList<>();
    private Long elegido;
    private static final long[] RAPIDAS = {5, 10, 20};

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTransferirBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_transferir);

        modelo = new ViewModelProvider(this).get(TransferirViewModel.class);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.enviar.setOnClickListener(v -> enviar(modelo.estado().getValue()));
        vista.hermanos.setOnCheckedStateChangeListener((g, ids) -> {
            elegido = ids.isEmpty() ? null : (Long) g.findViewById(ids.get(0)).getTag();
            comentar(modelo.estado().getValue());
        });
        vista.cantidad.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable t) {
                vista.campoCantidad.setError(null);
                comentar(modelo.estado().getValue());
            }
        });
        for (int idea : new int[]{R.string.transferir_idea_regalo, R.string.transferir_idea_devolver,
                R.string.transferir_idea_medias}) {
            Chip c = new Chip(this);
            c.setText(idea);
            c.setOnClickListener(v -> {
                vista.concepto.setText(idea);
                vista.campoConcepto.setError(null);
            });
            vista.ideas.addView(c);
        }
        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            vista.saldo.setText(getString(R.string.tienes_en_monedero, Textos.monedas(this, e.saldo)));
            boolean sinHermanos = !e.cargando && e.error == null && e.hermanos.isEmpty();
            vista.sinHermanos.setVisibility(sinHermanos ? View.VISIBLE : View.GONE);
            vista.formulario.setVisibility(e.hermanos.isEmpty() ? View.GONE : View.VISIBLE);
            pintarHermanos(e);
            pintarRapidas(e);
            comentar(e);
            vista.enviar.setEnabled(!e.cargando && e.saldo > 0);
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        modelo.mensaje().observe(this, m -> {
            String texto = m.tomar();
            if (texto != null) {
                vista.cantidad.setText(null);
                vista.concepto.setText(null);
                Dialogos.informar(this, getString(R.string.transferencia_titulo), texto);
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    /** Un chip por hermano con su avatar; si solo hay uno, ya viene elegido. */
    private void pintarHermanos(TransferirViewModel.Estado e) {
        List<Long> ids = new ArrayList<>();
        for (Dto.Miembro m : e.hermanos) {
            ids.add(m.id);
        }
        if (ids.equals(pintados)) {
            return;
        }
        pintados.clear();
        pintados.addAll(ids);
        vista.hermanos.removeAllViews();
        for (Dto.Miembro m : e.hermanos) {
            Chip c = new Chip(this);
            c.setId(View.generateViewId());
            c.setTag(m.id);
            c.setText(m.nombre);
            c.setCheckable(true);
            c.setChipIconResource(Avatares.dibujo(m.avatar));
            c.setChipIconVisible(true);
            c.setChipIconSizeResource(R.dimen.avatar_chip);
            c.setCheckedIconVisible(false);
            vista.hermanos.addView(c);
            if (m.id == (elegido == null ? -1 : elegido) || e.hermanos.size() == 1) {
                vista.hermanos.check(c.getId());
            }
        }
    }

    /** 5, 10 y 20, solo si las tiene. */
    private void pintarRapidas(TransferirViewModel.Estado e) {
        vista.rapidas.removeAllViews();
        for (long n : RAPIDAS) {
            if (n > e.saldo) {
                continue;
            }
            Chip c = new Chip(this);
            c.setText(getString(R.string.transferir_rapida, (int) n));
            c.setContentDescription(getString(R.string.transferir_rapida_descripcion, Textos.monedas(this, n)));
            c.setOnClickListener(v -> vista.cantidad.setText(String.valueOf(n)));
            vista.rapidas.addView(c);
        }
    }

    private Dto.Miembro hermanoElegido(TransferirViewModel.Estado e) {
        for (Dto.Miembro m : e.hermanos) {
            if (elegido != null && m.id == elegido) {
                return m;
            }
        }
        return null;
    }

    /** La ardilla comenta el envío mientras se escribe la cantidad. */
    private void comentar(TransferirViewModel.Estado e) {
        if (e == null) {
            return;
        }
        long cantidad = Dialogos.numero(vista.cantidad.getText());
        Dto.Miembro hermano = hermanoElegido(e);
        String texto;
        if (cantidad > e.saldo) {
            texto = getString(R.string.transferir_ardilla_falta, Textos.monedas(this, cantidad - e.saldo),
                    Textos.monedas(this, e.saldo));
        } else if (cantidad <= 0 || hermano == null) {
            texto = getString(R.string.transferir_ardilla_inicio, Textos.monedas(this, e.saldo));
        } else if (cantidad == e.saldo) {
            texto = getString(R.string.transferir_ardilla_todo, Textos.monedas(this, cantidad), hermano.nombre);
        } else {
            texto = getString(R.string.transferir_ardilla_queda, Textos.monedas(this, cantidad), hermano.nombre,
                    Textos.monedas(this, e.saldo - cantidad));
        }
        vista.ardilla.setText(texto);
    }

    private void enviar(TransferirViewModel.Estado e) {
        Dto.Miembro hermano = hermanoElegido(e);
        if (hermano == null) {
            Toast.makeText(this, R.string.transferir_elige_hermano, Toast.LENGTH_SHORT).show();
            return;
        }
        long cantidad = Dialogos.numero(vista.cantidad.getText());
        String concepto = AccesoAdultoActivity.texto(vista.concepto.getText());
        String errorCantidad = cantidad <= 0 ? getString(R.string.falta_cantidad)
                : cantidad > e.saldo ? getString(R.string.te_faltan, Textos.monedas(this, cantidad - e.saldo)) : null;
        vista.campoCantidad.setError(errorCantidad);
        vista.campoConcepto.setError(concepto.isEmpty() ? getString(R.string.transferir_falta_concepto) : null);
        if (errorCantidad != null || concepto.isEmpty()) {
            return;
        }
        Dialogos.confirmar(this, getString(R.string.transferir_confirmar_titulo),
                getString(R.string.transferir_confirmar, Textos.monedas(this, cantidad), hermano.nombre, concepto,
                        Textos.monedas(this, e.saldo - cantidad)),
                getString(R.string.transferir_enviar), () -> modelo.enviar(hermano, cantidad, concepto));
    }
}
