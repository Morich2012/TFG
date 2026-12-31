package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityPrestamosBinding;
import es.upm.tfg.app.databinding.DialogoPrestamoBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Préstamos entre hermanos (crédito y negociación). El hijo pide prestado con intereses y fecha,
 * acepta o rechaza lo que le piden y ve lo que debe y lo que le deben; el adulto aprueba o rechaza.
 */
public class PrestamosActivity extends Pantalla {

    private ActivityPrestamosBinding vista;
    private PrestamosViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityPrestamosBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_prestamos);

        modelo = new ViewModelProvider(this).get(PrestamosViewModel.class);
        boolean adulto = modelo.adulto;
        Ayuda.marcar(vista.explicacion, adulto ? R.string.prestamos_explicacion_adulto : R.string.prestamos_explicacion_hijo);
        vista.pedir.setVisibility(adulto ? View.GONE : View.VISIBLE);
        vista.pedir.setOnClickListener(v -> elegirHermano(modelo.estado().getValue()));
        vista.sinPrestamos.setText(R.string.sin_prestamos);
        AdaptadorTarjetas adaptador = new AdaptadorTarjetas();
        vista.prestamos.setLayoutManager(new LinearLayoutManager(this));
        vista.prestamos.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            adaptador.submitList(tarjetas(e, adulto));
            boolean listo = !e.cargando && e.error == null;
            vista.sinPrestamos.setVisibility(listo && e.prestamos.isEmpty() ? View.VISIBLE : View.GONE);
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
                Dialogos.informar(this, getString(R.string.titulo_prestamos), texto);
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

    private String textoEstado(Dto.Prestamo p, boolean adulto) {
        boolean debo = !adulto && p.prestatarioId == modelo.yo;
        String fecha = Textos.diaLargo(LocalDate.parse(p.fechaDevolucion));
        switch (p.estado) {
            case "PROPUESTO":
                return getString(debo ? R.string.prestamo_propuesto_yo : R.string.prestamo_propuesto_otro, p.prestamista);
            case "ACEPTADO":
                return getString(R.string.prestamo_aceptado);
            case "ACTIVO":
                return getString(debo ? R.string.prestamo_activo_debo : R.string.prestamo_activo_me_deben, fecha);
            case "VENCIDO":
                return getString(debo ? R.string.prestamo_vencido_debo : R.string.prestamo_vencido_me_deben);
            case "DEVUELTO":
                return getString(R.string.prestamo_devuelto);
            case "RECHAZADO":
                return getString(R.string.prestamo_rechazado);
            default:
                return getString(R.string.prestamo_cancelado);
        }
    }

    private List<Tarjeta> tarjetas(PrestamosViewModel.Estado e, boolean adulto) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Prestamo p : e.prestamos) {
            boolean debo = !adulto && p.prestatarioId == modelo.yo;
            boolean presto = !adulto && p.prestamistaId == modelo.yo;
            String titulo = adulto ? getString(R.string.prestamo_de_a, p.prestamista, p.prestatario)
                    : debo ? getString(R.string.prestamo_me_presta, p.prestamista)
                    : getString(R.string.prestamo_le_presto, p.prestatario);
            String detalle = getString(R.string.prestamo_condiciones, Textos.monedas(this, p.cantidad),
                    Textos.monedas(this, p.intereses), Textos.monedas(this, p.aDevolver),
                    Textos.diaLargo(LocalDate.parse(p.fechaDevolucion)))
                    + (p.motivo == null ? "" : "\n«" + p.motivo + "»") + "\n" + textoEstado(p, adulto);
            Tarjeta.Builder t = Tarjeta.de("p" + p.id, titulo).cifra(Textos.monedas(this, p.cantidad)).detalle(detalle);
            if (presto && "PROPUESTO".equals(p.estado)) {
                t.principal(getString(R.string.aceptar), () -> Dialogos.confirmar(this,
                        getString(R.string.prestamo_aceptar_titulo, p.prestatario, Textos.monedas(this, p.cantidad)),
                        getString(R.string.prestamo_aceptar_explicacion, Textos.monedas(this, p.cantidad),
                                Textos.monedas(this, p.aDevolver)),
                        getString(R.string.aceptar), () -> modelo.cambiar(p, "ACEPTADO")), true);
                t.secundaria(getString(R.string.rechazar), () -> modelo.cambiar(p, "RECHAZADO"));
            } else if (debo && ("PROPUESTO".equals(p.estado) || "ACEPTADO".equals(p.estado))) {
                t.secundaria(getString(R.string.prestamo_cancelar), () -> modelo.cambiar(p, "CANCELADO"));
            } else if (debo && ("ACTIVO".equals(p.estado) || "VENCIDO".equals(p.estado))) {
                t.principal(getString(R.string.prestamo_devolver_ya), () -> Dialogos.confirmar(this,
                        getString(R.string.prestamo_devolver_titulo, Textos.monedas(this, p.aDevolver)),
                        getString(R.string.prestamo_devolver_explicacion, p.prestamista), getString(R.string.devolver),
                        () -> modelo.cambiar(p, "DEVUELTO")), e.saldo >= p.aDevolver);
            } else if (adulto && "ACEPTADO".equals(p.estado)) {
                t.principal(getString(R.string.aprobar), () -> modelo.cambiar(p, "ACTIVO"), true);
                t.secundaria(getString(R.string.rechazar), () -> modelo.cambiar(p, "RECHAZADO"));
            }
            lista.add(t.crear());
        }
        return lista;
    }

    private void elegirHermano(PrestamosViewModel.Estado e) {
        if (e.hermanos.isEmpty()) {
            Toast.makeText(this, R.string.prestamo_sin_hermanos, Toast.LENGTH_LONG).show();
            return;
        }
        String[] nombres = new String[e.hermanos.size()];
        for (int i = 0; i < nombres.length; i++) {
            nombres[i] = e.hermanos.get(i).nombre;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.prestamo_a_quien)
                .setItems(nombres, (d, i) -> pedirCondiciones(e.hermanos.get(i)))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /** Cantidad, intereses y plazo; el resumen dice en vivo cuánto tendrá que devolver y qué interés supone. */
    private void pedirCondiciones(Dto.Miembro hermano) {
        DialogoPrestamoBinding d = DialogoPrestamoBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoCantidad);
        CampoEuros.poner(d.campoIntereses);
        d.dias.setText(String.valueOf(7));
        d.intereses.setText(String.valueOf(0));
        TextWatcher resumen = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                long cantidad = Dialogos.numero(d.cantidad.getText());
                long intereses = Dialogos.numero(d.intereses.getText());
                long dias = Dialogos.numero(d.dias.getText());
                d.resumen.setText(cantidad <= 0 || dias <= 0 ? null : getString(R.string.prestamo_resumen,
                        Textos.monedas(PrestamosActivity.this, cantidad + intereses),
                        Textos.diaLargo(LocalDate.now().plusDays(dias)), String.valueOf(intereses * 100 / cantidad)));
            }
        };
        d.cantidad.addTextChangedListener(resumen);
        d.intereses.addTextChangedListener(resumen);
        d.dias.addTextChangedListener(resumen);
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.prestamo_pedir_a, hermano.nombre))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.prestamo_proponer, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            long cantidad = Dialogos.numero(d.cantidad.getText());
            long intereses = Dialogos.numero(d.intereses.getText());
            long dias = Dialogos.numero(d.dias.getText());
            d.campoCantidad.setError(cantidad < 1 || cantidad > 1000 ? getString(R.string.prestamo_cantidad_error) : null);
            d.campoIntereses.setError(intereses * 2 > cantidad ? getString(R.string.prestamo_intereses_error) : null);
            d.campoDias.setError(dias < 1 || dias > 60 ? getString(R.string.prestamo_dias_error) : null);
            if (cantidad < 1 || cantidad > 1000 || intereses * 2 > cantidad || dias < 1 || dias > 60) {
                return false;
            }
            String motivo = AccesoAdultoActivity.texto(d.motivo.getText());
            modelo.pedir(hermano, cantidad, intereses, (int) dias, motivo.isEmpty() ? null : motivo);
            return true;
        });
    }
}
