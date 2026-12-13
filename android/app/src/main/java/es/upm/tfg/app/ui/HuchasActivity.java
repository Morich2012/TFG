package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.databinding.ActivityHuchasBinding;
import es.upm.tfg.app.databinding.DialogoHuchaBinding;

/**
 * Huchas del hijo (RF-18, RF-19). Cada hucha enseña cuánto le falta para su meta y, si la familia
 * tiene interés, cuánto tendría si no la toca durante diez periodos, comparando interés simple y
 * compuesto: la idea es que vea que el tiempo hace crecer el dinero.
 */
public class HuchasActivity extends AppCompatActivity {

    /** Periodos de la proyección que se enseña en cada hucha. */
    private static final int PERIODOS = 10;

    private ActivityHuchasBinding vista;
    private HuchasViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityHuchasBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        modelo = new ViewModelProvider(this).get(HuchasViewModel.class);
        AdaptadorTarjetas huchas = new AdaptadorTarjetas();
        vista.huchas.setLayoutManager(new LinearLayoutManager(this));
        vista.huchas.setAdapter(huchas);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.nueva.setOnClickListener(v -> pedirHucha(null));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.saldo.setText(Textos.monedas(this, e.saldo));
            vista.saldoEuros.setVisibility(View.GONE);
            vista.interes.setText(textoInteres(e));
            huchas.submitList(tarjetas(e));
            vista.sinHuchas.setVisibility(!e.cargando && e.error == null && e.huchas.isEmpty() ? View.VISIBLE : View.GONE);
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
                Dialogos.informar(this, getString(R.string.enhorabuena), texto);
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private String periodo(Dto.ReglaInteres r, int n) {
        return getResources().getQuantityString("MENSUAL".equals(r.periodicidad) ? R.plurals.meses : R.plurals.semanas, n, n);
    }

    private String textoInteres(HuchasViewModel.Estado e) {
        if (!e.hayInteres()) {
            return getString(R.string.sin_interes);
        }
        Dto.ReglaInteres r = e.interes;
        boolean compuesto = "COMPUESTO".equals(r.modalidad);
        return getString(R.string.con_interes, Finanzas.tipo(r.tipoPb),
                getString("MENSUAL".equals(r.periodicidad) ? R.string.cada_mes : R.string.cada_semana).toLowerCase(Locale.ROOT),
                getString(compuesto ? R.string.explica_compuesto : R.string.explica_simple),
                r.proximaLiquidacion == null ? "—" : Textos.dia(r.proximaLiquidacion));
    }

    private List<Tarjeta> tarjetas(HuchasViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Cuenta h : e.huchas) {
            long meta = h.meta == null ? 0 : h.meta;
            StringBuilder detalle = new StringBuilder(h.saldo >= meta ? getString(R.string.meta_conseguida)
                    : getString(R.string.te_faltan, Textos.monedas(this, meta - h.saldo)));
            if (h.interesGenerado > 0) {
                detalle.append('\n').append(getString(R.string.interes_ganado, Textos.monedas(this, h.interesGenerado)));
            }
            if (e.hayInteres() && h.saldo > 0) {
                Dto.ReglaInteres r = e.interes;
                boolean compuesto = "COMPUESTO".equals(r.modalidad);
                long tras = Finanzas.saldoTras(h.saldo, h.interesGenerado, r.tipoPb, compuesto, PERIODOS);
                detalle.append('\n').append(getString(R.string.proyeccion, periodo(r, PERIODOS), Textos.monedas(this, tras)));
                if (!compuesto) {
                    long conCompuesto = Finanzas.saldoTras(h.saldo, h.interesGenerado, r.tipoPb, true, PERIODOS);
                    detalle.append(' ').append(getString(R.string.proyeccion_compuesto, conCompuesto));
                }
                if (h.saldo < meta) {
                    int n = Finanzas.periodosHastaMeta(h.saldo, h.interesGenerado, meta, r.tipoPb, compuesto);
                    detalle.append('\n').append(n > 0 ? getString(R.string.solo_interes_meta, periodo(r, n))
                            : getString(R.string.solo_interes_no_llega));
                }
            }
            lista.add(Tarjeta.de("h" + h.id, h.nombre)
                    .cifra(getString(R.string.de_meta, h.saldo, meta))
                    .progreso(Finanzas.porcentaje(h.saldo, meta))
                    .detalle(detalle.toString())
                    .secundaria(getString(R.string.sacar), () -> pedirRetirada(h))
                    .principal(getString(R.string.meter), () -> pedirAportacion(h, e.saldo), e.saldo > 0)
                    .alPulsar(() -> pedirHucha(h))
                    .crear());
        }
        return lista;
    }

    /** Nueva hucha, o cambiar el nombre o la meta de {@code existente}. */
    private void pedirHucha(Dto.Cuenta existente) {
        DialogoHuchaBinding d = DialogoHuchaBinding.inflate(getLayoutInflater());
        if (existente != null) {
            d.nombre.setText(existente.nombre);
            d.meta.setText(existente.meta == null ? "" : String.valueOf(existente.meta));
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.nueva_hucha : R.string.editar_hucha)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(existente == null ? R.string.crear : R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            long meta = Dialogos.numero(d.meta.getText());
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoMeta.setError(meta > 0 ? null : getString(R.string.falta_cantidad));
            if (nombre.isEmpty() || meta <= 0) {
                return false;
            }
            if (existente != null) {
                modelo.editar(existente, nombre.equals(existente.nombre) ? null : nombre,
                        existente.meta != null && meta == existente.meta ? null : meta);
                return true;
            }
            modelo.crear(nombre, meta);
            return true;
        });
    }

    private void pedirAportacion(Dto.Cuenta h, long saldo) {
        Dialogos.pedirCantidad(this, getString(R.string.meter_en, h.nombre),
                getString(R.string.tienes_en_monedero, Textos.monedas(this, saldo)),
                n -> n > saldo ? getString(R.string.te_faltan, Textos.monedas(this, n - saldo))
                        : getString(R.string.te_quedarian, Textos.monedas(this, saldo - n)),
                getString(R.string.meter), n -> modelo.aportar(h, n), null, null);
    }

    private void pedirRetirada(Dto.Cuenta h) {
        Dialogos.pedirCantidad(this, getString(R.string.sacar_de, h.nombre),
                getString(R.string.sacar_explicacion, Textos.monedas(this, h.saldo)), null,
                getString(R.string.sacar), n -> modelo.retirar(h, n),
                getString(R.string.cerrar_hucha), () -> Dialogos.confirmar(this,
                        getString(R.string.cerrar_hucha_titulo, h.nombre),
                        getString(R.string.cerrar_hucha_mensaje, Textos.monedas(this, h.saldo)),
                        getString(R.string.cerrar_hucha), () -> modelo.cerrar(h)));
    }
}
