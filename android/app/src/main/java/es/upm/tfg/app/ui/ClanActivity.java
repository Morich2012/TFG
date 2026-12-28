package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityClanBinding;
import es.upm.tfg.app.databinding.DialogoMegahuchaBinding;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * El Clan de la familia (RF-46 a RF-48). Arriba, la megahucha: un tarro que se llena con lo que
 * aporta cada hijo, quién ha puesto cuánto y lo que falta; un adulto la crea, la cambia y la usa.
 * Debajo, el muro: frases hechas de un toque o un texto propio de hasta 140 caracteres, los avisos
 * automáticos de logros y aportaciones, y las reacciones. Un adulto puede borrar cualquier mensaje.
 */
public class ClanActivity extends AppCompatActivity {

    private static final int[] FRASES = {R.string.muro_frase_1, R.string.muro_frase_2, R.string.muro_frase_3,
            R.string.muro_frase_4, R.string.muro_frase_5, R.string.muro_frase_6};

    private ActivityClanBinding vista;
    private ClanViewModel modelo;
    /** El saldo del monedero del hijo, para explicar lo que le quedaría al aportar (-1 si no se sabe). */
    private long monedero = -1;
    /** Para celebrar solo cuando la megahucha pasa a estar llena mientras se mira. */
    private Boolean estabaLlena;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityClanBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_clan);

        modelo = new ViewModelProvider(this).get(ClanViewModel.class);
        AdaptadorMuro mensajes = new AdaptadorMuro(modelo::reaccionar, this::confirmarBorrar);
        vista.mensajes.setLayoutManager(new LinearLayoutManager(this));
        vista.mensajes.setAdapter(mensajes);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        for (int f : FRASES) {
            Chip chip = new Chip(this);
            chip.setText(f);
            chip.setOnClickListener(v -> {
                ArdillaViva.saltar(v);
                enviar(getString(f));
            });
            vista.frases.addView(chip);
        }
        vista.enviar.setOnClickListener(v -> {
            String t = vista.texto.getText() == null ? "" : vista.texto.getText().toString().strip();
            if (t.isEmpty()) {
                vista.campoTexto.setError(getString(R.string.muro_escribe));
                return;
            }
            vista.campoTexto.setError(null);
            ArdillaViva.saltar(v);
            enviar(t);
        });
        vista.tarro.setOnClickListener(v -> vista.tarro.agitar());

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            pintarMegahucha(e.megahucha);
            mensajes.submitList(e.muro);
            vista.sinMensajes.setVisibility(!e.cargando && e.error == null && e.muro.isEmpty() ? View.VISIBLE : View.GONE);
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        if (!modelo.adulto) {
            cargarMonedero();
        }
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

    private void cargarMonedero() {
        var cliente = Navegacion.app(this).cliente();
        long familia = Navegacion.app(this).almacen().sesion().familiaId;
        cliente.enviar(cliente.api().listarCuentas(familia), new es.upm.tfg.app.datos.ClienteApi.Resultado<>() {
            @Override
            public void ok(List<Dto.Cuenta> cuentas) {
                for (Dto.Cuenta c : cuentas) {
                    if ("MONEDERO".equals(c.tipo)) {
                        monedero = c.saldo;
                    }
                }
            }

            @Override
            public void error(ErrorApi e) {
                // Sin el saldo solo se pierde la ayuda del diálogo; el servidor comprueba igualmente.
            }
        });
    }

    private void enviar(String texto) {
        vista.enviar.setEnabled(false);
        modelo.escribir(texto, () -> {
            vista.texto.setText(null);
            vista.desliza.post(() -> vista.desliza.smoothScrollTo(0, vista.mensajes.getTop()));
        });
        vista.enviar.postDelayed(() -> vista.enviar.setEnabled(true), 800);
    }

    private void confirmarBorrar(Dto.MensajeMuro m) {
        Dialogos.confirmar(this, getString(R.string.muro_borrar_pregunta), getString(R.string.muro_borrar_explicacion),
                getString(R.string.muro_borrar), () -> modelo.borrar(m));
    }

    /** El tarro con lo que lleva, quién ha puesto cuánto y los botones de cada rol. */
    private void pintarMegahucha(Dto.Megahucha m) {
        boolean existe = m != null && m.existe;
        vista.filaMegahucha.setVisibility(existe ? View.VISIBLE : View.GONE);
        vista.sinMegahucha.setVisibility(m != null && !existe ? View.VISIBLE : View.GONE);
        vista.sinMegahucha.setText(modelo.adulto ? R.string.megahucha_sin_adulto : R.string.megahucha_sin_hijo);
        vista.megaPrincipal.setVisibility(View.GONE);
        vista.megaSecundario.setVisibility(View.GONE);
        if (m == null) {
            return;
        }
        if (!existe) {
            estabaLlena = null;
            if (modelo.adulto) {
                vista.megaPrincipal.setVisibility(View.VISIBLE);
                vista.megaPrincipal.setText(R.string.megahucha_crear);
                vista.megaPrincipal.setOnClickListener(v -> pedirMegahucha(null));
            }
            return;
        }
        vista.tarro.poner(m.porcentaje(), false);
        vista.tarro.setContentDescription(getString(R.string.megahucha_descripcion, m.nombre,
                Textos.monedas(this, m.saldo), Textos.monedas(this, m.meta)));
        vista.megaNombre.setText(m.nombre);
        vista.megaCifra.setText(getString(R.string.megahucha_cifra, Textos.numero(m.saldo), Textos.monedas(this, m.meta),
                m.llena() ? getString(R.string.megahucha_llena)
                        : getString(R.string.megahucha_falta, Textos.monedas(this, m.meta - m.saldo))));
        vista.megaQuien.setText(quien(m));
        if (Boolean.FALSE.equals(estabaLlena) && m.llena()) {
            Confeti.lanzar(this);
            Dialogos.informar(this, getString(R.string.megahucha_titulo), getString(R.string.megahucha_llena_aviso));
        }
        estabaLlena = m.llena();
        if (modelo.adulto) {
            vista.megaSecundario.setVisibility(View.VISIBLE);
            vista.megaSecundario.setText(R.string.megahucha_cambiar);
            vista.megaSecundario.setOnClickListener(v -> pedirMegahucha(m));
            // Vacía no hay nada que usar: solo se puede cambiar.
            vista.megaPrincipal.setVisibility(m.saldo > 0 ? View.VISIBLE : View.GONE);
            vista.megaPrincipal.setText(R.string.megahucha_usar);
            vista.megaPrincipal.setOnClickListener(v -> Dialogos.confirmar(this,
                    getString(R.string.megahucha_usar_pregunta),
                    getString(R.string.megahucha_usar_explicacion, Textos.monedas(this, m.saldo), m.nombre),
                    getString(R.string.megahucha_usar), modelo::usar));
        } else if (!m.llena()) {
            vista.megaPrincipal.setVisibility(View.VISIBLE);
            vista.megaPrincipal.setText(R.string.megahucha_aportar);
            vista.megaPrincipal.setOnClickListener(v -> aportar(m));
        }
    }

    private String quien(Dto.Megahucha m) {
        if (m.aportaciones.isEmpty()) {
            return getString(R.string.megahucha_nadie);
        }
        List<String> lineas = new ArrayList<>();
        for (Dto.AportacionMiembro a : m.aportaciones) {
            lineas.add(getString(R.string.megahucha_quien, a.nombre, Textos.monedas(this, a.total)));
        }
        return String.join("\n", lineas);
    }

    private void aportar(Dto.Megahucha m) {
        Dialogos.pedirCantidad(this, getString(R.string.megahucha_aportar_titulo, m.nombre),
                getString(R.string.megahucha_aportar_explicacion),
                monedero < 0 ? null : n -> getString(R.string.megahucha_aportar_ayuda,
                        Textos.monedas(this, Math.max(0, monedero - n))),
                getString(R.string.megahucha_aportar), n -> modelo.aportar(n, x -> {
                    monedero = Math.max(0, monedero - n);
                    vista.tarro.agitar();
                }), null, null);
    }

    /** Crear (m == null) o cambiar la megahucha. */
    private void pedirMegahucha(Dto.Megahucha m) {
        DialogoMegahuchaBinding d = DialogoMegahuchaBinding.inflate(getLayoutInflater());
        if (m != null) {
            d.nombre.setText(m.nombre);
            d.meta.setText(String.valueOf(m.meta));
        }
        Dialogos.aceptarSiValido(new MaterialAlertDialogBuilder(this)
                .setTitle(m == null ? R.string.megahucha_crear : R.string.megahucha_cambiar)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null)
                .show(), () -> {
                    String nombre = d.nombre.getText() == null ? "" : d.nombre.getText().toString().strip();
                    long meta = Dialogos.numero(d.meta.getText());
                    d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.megahucha_nombre) : null);
                    d.campoMeta.setError(meta > 0 ? null : getString(R.string.falta_cantidad));
                    if (nombre.isEmpty() || meta <= 0) {
                        return false;
                    }
                    modelo.configurar(nombre, meta);
                    return true;
                });
    }
}
