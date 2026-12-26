package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityBoteBinding;
import es.upm.tfg.app.databinding.DialogoBoteBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * El bote común (impuestos y bienes comunes). El hijo ve qué parte de cada tarea va al bote, cuánto
 * lleva la familia y en qué se ha gastado; el adulto fija el porcentaje y la meta y decide el gasto.
 */
public class BoteActivity extends AppCompatActivity {

    private ActivityBoteBinding vista;
    private BoteViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityBoteBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_bote);

        modelo = new ViewModelProvider(this).get(BoteViewModel.class);
        boolean adulto = modelo.adulto;
        vista.configurar.setVisibility(adulto ? View.VISIBLE : View.GONE);
        vista.configurar.setOnClickListener(v -> pedirConfig(modelo.estado().getValue().bote));
        vista.gastar.setOnClickListener(v -> pedirGasto(modelo.estado().getValue().bote));
        vista.sinAportaciones.setText(R.string.bote_sin_aportaciones);
        vista.sinGastos.setText(R.string.bote_sin_gastos);
        AdaptadorTarjetas aportaciones = new AdaptadorTarjetas();
        AdaptadorTarjetas gastos = new AdaptadorTarjetas();
        vista.aportaciones.setLayoutManager(new LinearLayoutManager(this));
        vista.aportaciones.setAdapter(aportaciones);
        vista.gastos.setLayoutManager(new LinearLayoutManager(this));
        vista.gastos.setAdapter(gastos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            if (e.bote != null) {
                pintar(e.bote, adulto);
                aportaciones.submitList(tarjetasAportaciones(e.bote));
                gastos.submitList(tarjetasGastos(e.bote));
                boolean listo = !e.cargando && e.error == null && e.bote.configurado;
                vista.sinAportaciones.setVisibility(listo && e.bote.aportaciones.isEmpty() ? View.VISIBLE : View.GONE);
                vista.sinGastos.setVisibility(listo && e.bote.gastos.isEmpty() ? View.VISIBLE : View.GONE);
            }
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
                Dialogos.informar(this, getString(R.string.titulo_bote), texto);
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

    private void pintar(Dto.Bote b, boolean adulto) {
        if (!b.configurado) {
            vista.nombre.setText(R.string.titulo_bote);
            vista.saldo.setText(null);
            vista.progreso.setVisibility(View.GONE);
            Ayuda.marcar(vista.explicacion, adulto ? R.string.bote_sin_crear_adulto : R.string.bote_sin_crear_hijo);
            vista.configurar.setText(R.string.bote_crear);
            vista.gastar.setVisibility(View.GONE);
            return;
        }
        vista.nombre.setText(b.nombre);
        vista.saldo.setText(Textos.monedas(this, b.saldo));
        if (b.meta != null) {
            vista.progreso.setVisibility(View.VISIBLE);
            vista.progreso.setMax(100);
            vista.progreso.setProgress((int) Math.min(100, b.saldo * 100 / b.meta));
        } else {
            vista.progreso.setVisibility(View.GONE);
        }
        StringBuilder texto = new StringBuilder(b.porcentaje == 0 ? getString(R.string.bote_parado)
                : getString(adulto ? R.string.bote_explicacion_adulto : R.string.bote_explicacion_hijo,
                        String.valueOf(b.porcentaje), Textos.monedas(this, b.porcentaje / 10)));
        if (b.meta != null) {
            texto.append("\n").append(b.saldo >= b.meta ? getString(R.string.bote_meta_cumplida, Textos.monedas(this, b.meta))
                    : getString(R.string.bote_meta_falta, Textos.monedas(this, b.meta - b.saldo), Textos.monedas(this, b.meta)));
        }
        texto.append("\n").append(getString(R.string.bote_quien_decide));
        Ayuda.marcar(vista.explicacion, texto);
        vista.configurar.setText(R.string.bote_cambiar);
        vista.gastar.setVisibility(adulto && b.saldo > 0 ? View.VISIBLE : View.GONE);
    }

    private List<Tarjeta> tarjetasAportaciones(Dto.Bote b) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Bote.Aportacion a : b.aportaciones) {
            lista.add(Tarjeta.de("a" + a.miembroId, a.nombre).cifra(Textos.monedas(this, a.total)).crear());
        }
        return lista;
    }

    private List<Tarjeta> tarjetasGastos(Dto.Bote b) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Bote.Gasto g : b.gastos) {
            lista.add(Tarjeta.de("g" + g.movimientoId, g.concepto).cifra(Textos.monedas(this, g.importe))
                    .detalle(Textos.fecha(g.fecha)).crear());
        }
        return lista;
    }

    private void pedirConfig(Dto.Bote b) {
        DialogoBoteBinding d = DialogoBoteBinding.inflate(getLayoutInflater());
        if (b != null && b.configurado) {
            d.nombre.setText(b.nombre);
            d.porcentaje.setText(String.valueOf(b.porcentaje));
            if (b.meta != null) {
                d.meta.setText(String.valueOf(b.meta));
            }
        } else {
            d.porcentaje.setText(String.valueOf(10));
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(b != null && b.configurado ? R.string.bote_cambiar : R.string.bote_crear)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            String textoPorcentaje = AccesoAdultoActivity.texto(d.porcentaje.getText());
            long porcentaje = textoPorcentaje.isEmpty() ? -1 : Dialogos.numero(textoPorcentaje);
            long meta = Dialogos.numero(d.meta.getText());
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoPorcentaje.setError(porcentaje < 0 || porcentaje > 50 ? getString(R.string.bote_porcentaje_error) : null);
            if (nombre.isEmpty() || porcentaje < 0 || porcentaje > 50) {
                return false;
            }
            modelo.configurar(nombre, (int) porcentaje, meta > 0 ? meta : null);
            return true;
        });
    }

    private void pedirGasto(Dto.Bote b) {
        if (b == null) {
            return;
        }
        Dialogos.pedirCantidad(this, getString(R.string.bote_gastar),
                getString(R.string.bote_gastar_explicacion, Textos.monedas(this, b.saldo)), null,
                getString(R.string.bote_gastar), cantidad -> {
                    if (cantidad > b.saldo) {
                        Toast.makeText(this, getString(R.string.bote_no_llega, Textos.monedas(this, b.saldo)),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    modelo.gastar(cantidad, b.nombre);
                }, null, null);
    }
}
