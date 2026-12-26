package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityServiciosBinding;
import es.upm.tfg.app.databinding.DialogoServicioBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Mis servicios (emprendimiento). El hijo ofrece algo que sabe hacer y decide su precio; cuando se
 * lo contratan, lo hace y avisa con «¡Hecho!». El adulto ve aquí lo que ofrecen sus hijos, lo
 * contrata y lo paga al terminar (también desde los pendientes de su inicio).
 */
public class ServiciosActivity extends AppCompatActivity {

    private ActivityServiciosBinding vista;
    private ServiciosViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityServiciosBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        modelo = new ViewModelProvider(this).get(ServiciosViewModel.class);
        boolean adulto = modelo.adulto;
        setTitle(adulto ? R.string.titulo_servicios_adulto : R.string.titulo_servicios_hijo);
        Ayuda.marcar(vista.explicacion, adulto ? R.string.servicios_explicacion_adulto : R.string.servicios_explicacion_hijo);
        vista.ofrecer.setVisibility(adulto ? View.GONE : View.VISIBLE);
        vista.ofrecer.setOnClickListener(v -> pedirServicio(modelo.estado().getValue()));
        vista.sinContratos.setText(adulto ? R.string.sin_contratos_adulto : R.string.sin_contratos_hijo);
        vista.sinServicios.setText(adulto ? R.string.sin_servicios_adulto : R.string.sin_servicios_hijo);
        AdaptadorTarjetas servicios = new AdaptadorTarjetas();
        AdaptadorTarjetas contratos = new AdaptadorTarjetas();
        vista.servicios.setLayoutManager(new LinearLayoutManager(this));
        vista.servicios.setAdapter(servicios);
        vista.contratos.setLayoutManager(new LinearLayoutManager(this));
        vista.contratos.setAdapter(contratos);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            servicios.submitList(tarjetasServicios(e, adulto));
            contratos.submitList(tarjetasContratos(e, adulto));
            boolean listo = !e.cargando && e.error == null;
            vista.sinServicios.setVisibility(listo && e.servicios.isEmpty() ? View.VISIBLE : View.GONE);
            vista.sinContratos.setVisibility(listo && e.contratos.isEmpty() ? View.VISIBLE : View.GONE);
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
                Dialogos.informar(this, getString(adulto ? R.string.titulo_servicios_adulto : R.string.titulo_servicios_hijo),
                        texto);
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

    private List<Tarjeta> tarjetasServicios(ServiciosViewModel.Estado e, boolean adulto) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Servicio s : e.servicios) {
            String detalle = (s.descripcion == null ? "" : s.descripcion + "\n")
                    + (s.vecesPagado == 0 ? getString(R.string.servicio_ninguna_vez)
                            : getResources().getQuantityString(R.plurals.servicio_veces, s.vecesPagado, s.vecesPagado));
            Tarjeta.Builder t = Tarjeta.de("s" + s.id, adulto ? getString(R.string.servicio_de, s.nombre, e.nombre(s.hijoId))
                            : s.nombre)
                    .cifra(Textos.monedas(this, s.precio))
                    .detalle(detalle);
            if (adulto) {
                t.principal(getString(R.string.contratar), () -> Dialogos.confirmar(this,
                        getString(R.string.contratar_titulo, s.nombre),
                        getString(R.string.contratar_explicacion, e.nombre(s.hijoId), Textos.monedas(this, s.precio)),
                        getString(R.string.contratar), () -> modelo.contratar(s)), true);
            } else {
                t.secundaria(getString(R.string.retirar), () -> Dialogos.confirmar(this,
                        getString(R.string.servicio_retirar_titulo, s.nombre), getString(R.string.servicio_retirar_mensaje),
                        getString(R.string.retirar), () -> modelo.retirar(s)));
            }
            lista.add(t.crear());
        }
        return lista;
    }

    private List<Tarjeta> tarjetasContratos(ServiciosViewModel.Estado e, boolean adulto) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Contrato c : e.contratos) {
            boolean hecho = "HECHO".equals(c.estado);
            Tarjeta.Builder t = Tarjeta.de("c" + c.id,
                            adulto ? getString(R.string.servicio_de, c.nombreServicio, e.nombre(c.hijoId)) : c.nombreServicio)
                    .cifra(Textos.monedas(this, c.precio));
            if (adulto) {
                t.detalle(getString(hecho ? R.string.contrato_hecho_adulto : R.string.contrato_esperando_adulto,
                        e.nombre(c.hijoId)));
                if (hecho) {
                    t.principal(getString(R.string.pagar), () -> modelo.cambiar(c, "PAGADO"), true);
                }
                t.secundaria(getString(R.string.cancelar_contrato), () -> Dialogos.confirmar(this,
                        getString(R.string.cancelar_contrato_titulo, c.nombreServicio),
                        getString(R.string.cancelar_contrato_mensaje), getString(R.string.cancelar_contrato),
                        () -> modelo.cambiar(c, "CANCELADO")));
            } else {
                t.detalle(getString(hecho ? R.string.contrato_hecho_hijo : R.string.contrato_esperando_hijo));
                if (!hecho) {
                    t.principal(getString(R.string.ya_esta_hecho), () -> modelo.cambiar(c, "HECHO"), true);
                }
            }
            lista.add(t.crear());
        }
        return lista;
    }

    /** Ofrecer un servicio: nombre, qué incluye y precio, comparado con lo que suele pagar una tarea suya. */
    private void pedirServicio(ServiciosViewModel.Estado e) {
        DialogoServicioBinding d = DialogoServicioBinding.inflate(getLayoutInflater());
        if (e.tarea != null) {
            d.campoPrecio.setHelperText(getString(R.string.servicio_precio_referencia, e.tarea.titulo,
                    Textos.monedas(this, e.tarea.paga)));
        }
        d.precio.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                d.campoPrecio.setError(null);
            }
        });
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.servicio_ofrecer)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.publicar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            String descripcion = AccesoAdultoActivity.texto(d.descripcion.getText());
            long precio = Dialogos.numero(d.precio.getText());
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoPrecio.setError(precio <= 0 ? getString(R.string.falta_cantidad)
                    : precio > 1000 ? getString(R.string.servicio_precio_maximo) : null);
            if (nombre.isEmpty() || precio <= 0 || precio > 1000) {
                return false;
            }
            modelo.ofrecer(nombre, descripcion.isEmpty() ? null : descripcion, precio);
            return true;
        });
    }
}
