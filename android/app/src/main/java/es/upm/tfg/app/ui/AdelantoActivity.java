package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityAdelantoBinding;
import es.upm.tfg.app.datos.Adelantos;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Pedir un adelanto de la paga (mecánica ADELANTO_PAGA): lo que cuesta pedir prestado. Antes de
 * pedirlo ve, con sus números, que recibe ahora y que la próxima paga llegará más pequeña de lo que
 * le dieron: «recibes 10 ahora y el lunes te quitan 11». Los padres lo aprueban desde su inicio.
 */
public class AdelantoActivity extends AppCompatActivity {

    private ActivityAdelantoBinding vista;
    private AdelantoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityAdelantoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_adelanto);

        modelo = new ViewModelProvider(this).get(AdelantoViewModel.class);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.pedir.setOnClickListener(v -> pedir(modelo.estado().getValue()));
        vista.cantidad.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int d) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                vista.campo.setError(null);
                vista.campo.setHelperText(ayuda(modelo.estado().getValue(), Dialogos.numero(s)));
            }
        });
        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            Ayuda.marcar(vista.situacion, situacion(e));
            boolean puedePedir = !e.cargando && e.error == null && e.hayPaga() && e.abierto == null
                    && Adelantos.maximo(e.paga.cantidad) > 0;
            vista.campo.setVisibility(puedePedir ? View.VISIBLE : View.GONE);
            vista.pedir.setVisibility(puedePedir ? View.VISIBLE : View.GONE);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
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
                Dialogos.informar(this, getString(R.string.titulo_adelanto), texto);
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

    private String proxima(Dto.ReglaPaga p) {
        return p.proximaPaga == null ? getString(R.string.adelanto_proxima_paga) : Textos.dia(p.proximaPaga);
    }

    private String situacion(AdelantoViewModel.Estado e) {
        if (e.cargando && e.paga == null) {
            return null;
        }
        if (e.abierto != null) {
            Dto.Adelanto a = e.abierto;
            return "PEDIDO".equals(a.estado)
                    ? getString(R.string.adelanto_esperando, Textos.monedas(this, a.cantidad))
                    : getString(R.string.adelanto_aprobado, Textos.monedas(this, a.cantidad),
                            e.paga == null ? getString(R.string.adelanto_proxima_paga) : proxima(e.paga),
                            Textos.monedas(this, a.aDevolver));
        }
        if (!e.hayPaga()) {
            return getString(R.string.adelanto_sin_paga);
        }
        long maximo = Adelantos.maximo(e.paga.cantidad);
        if (maximo <= 0) {
            return getString(R.string.adelanto_paga_pequena);
        }
        return getString(R.string.adelanto_puedes, Textos.monedas(this, e.paga.cantidad), proxima(e.paga),
                Textos.monedas(this, maximo));
    }

    /** «Recibes 10 ahora y el lunes te quitan 11: te llegarán 9 en vez de 20.» */
    private String ayuda(AdelantoViewModel.Estado e, long n) {
        if (n <= 0 || !e.hayPaga()) {
            return null;
        }
        long maximo = Adelantos.maximo(e.paga.cantidad);
        if (n > maximo) {
            return getString(R.string.adelanto_maximo, Textos.monedas(this, maximo));
        }
        return getString(R.string.adelanto_ayuda, Textos.monedas(this, n), proxima(e.paga),
                Textos.monedas(this, n + Adelantos.comision(n)),
                Textos.monedas(this, Adelantos.pagaQueQueda(e.paga.cantidad, n)),
                Textos.monedas(this, e.paga.cantidad));
    }

    private void pedir(AdelantoViewModel.Estado e) {
        long n = Dialogos.numero(vista.cantidad.getText());
        if (n <= 0 || !e.hayPaga() || n > Adelantos.maximo(e.paga.cantidad)) {
            vista.campo.setError(n <= 0 ? getString(R.string.falta_cantidad)
                    : getString(R.string.adelanto_maximo, Textos.monedas(this, Adelantos.maximo(e.paga.cantidad))));
            return;
        }
        Dialogos.confirmar(this, getString(R.string.adelanto_confirmar_titulo, Textos.monedas(this, n)),
                ayuda(e, n) + "\n\n" + getString(R.string.adelanto_pregunta),
                getString(R.string.adelanto_pedir), () -> modelo.pedir(n));
    }
}
