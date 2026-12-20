package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityTransferirBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Enviar monedas a un hermano (RF-13). El concepto es obligatorio: decir para qué es un pago es
 * lo primero que se aprende de una transferencia. Antes de enviar se confirma, porque no hay vuelta
 * atrás (solo un adulto puede corregir un movimiento).
 */
public class TransferirActivity extends AppCompatActivity {

    private ActivityTransferirBinding vista;
    private TransferirViewModel modelo;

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
            List<String> nombres = new ArrayList<>();
            for (Dto.Miembro m : e.hermanos) {
                nombres.add(m.nombre);
            }
            int elegido = vista.hermano.getSelectedItemPosition();
            vista.hermano.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nombres));
            if (elegido >= 0 && elegido < nombres.size()) {
                vista.hermano.setSelection(elegido);
            }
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

    private void enviar(TransferirViewModel.Estado e) {
        int i = vista.hermano.getSelectedItemPosition();
        if (i < 0 || i >= e.hermanos.size()) {
            return;
        }
        Dto.Miembro hermano = e.hermanos.get(i);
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
