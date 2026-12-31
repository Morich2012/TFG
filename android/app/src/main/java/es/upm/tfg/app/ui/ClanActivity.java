package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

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
 * El Clan de la familia (RF-46 a RF-48), como un chat. Arriba, fija, la tira de la megahucha: un
 * tarro pequeño, lo que lleva sobre la meta y una barra con lo que ha puesto cada uno en su color;
 * al tocarla se ve el detalle. Los hijos aportan y un adulto la crea, la cambia y la usa. En medio,
 * el muro: mensajes, avisos automáticos de logros y aportaciones, y reacciones (al tocar un mensaje).
 * Abajo, frases hechas de un toque o un texto propio de hasta 140 caracteres. Un adulto puede borrar
 * cualquier mensaje.
 */
public class ClanActivity extends Pantalla {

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
        AdaptadorMuro mensajes = new AdaptadorMuro(modelo.miembroId(), modelo::reaccionar, this::confirmarBorrar);
        LinearLayoutManager filas = new LinearLayoutManager(this);
        filas.setStackFromEnd(true); // como en un chat: lo último, abajo, junto al campo de escribir
        vista.mensajes.setLayoutManager(filas);
        vista.mensajes.setAdapter(mensajes);
        // Al abrir el teclado se encoge la lista: se sigue viendo el último mensaje.
        vista.mensajes.addOnLayoutChangeListener((v, l, a, r, b, ol, oa, or, ob) -> {
            if (b < ob && mensajes.getItemCount() > 0) {
                vista.mensajes.post(() -> vista.mensajes.scrollToPosition(mensajes.getItemCount() - 1));
            }
        });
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
                vista.texto.requestFocus();
                Animar.menear(vista.texto);
                return;
            }
            ArdillaViva.saltar(v);
            enviar(t);
        });
        vista.tarro.setOnClickListener(v -> vista.tarro.agitar());
        vista.tira.setOnClickListener(v -> detalle(modelo.estado().getValue().megahucha));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            pintarMegahucha(e.megahucha);
            int antes = mensajes.getItemCount();
            mensajes.poner(this, e.muro, () -> {
                // Al llegar mensajes nuevos (o la primera vez), se baja hasta el último.
                if (mensajes.getItemCount() > antes) {
                    vista.mensajes.scrollToPosition(mensajes.getItemCount() - 1);
                }
            });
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
        modelo.escribir(texto, () -> vista.texto.setText(null));
        vista.enviar.postDelayed(() -> vista.enviar.setEnabled(true), 800);
    }

    private void confirmarBorrar(Dto.MensajeMuro m) {
        Dialogos.confirmar(this, getString(R.string.muro_borrar_pregunta), getString(R.string.muro_borrar_explicacion),
                getString(R.string.muro_borrar), () -> modelo.borrar(m));
    }

    /** La tira de arriba: el tarro, lo que lleva sobre la meta, quién ha puesto cuánto y el botón de cada rol. */
    private void pintarMegahucha(Dto.Megahucha m) {
        vista.tira.setVisibility(m == null ? View.INVISIBLE : View.VISIBLE);
        if (m == null) {
            return;
        }
        boolean existe = m.existe;
        vista.megaPrincipal.setVisibility(View.GONE);
        // Sin megahucha no hay nada que valga euros (antes quedaba el texto de la anterior).
        vista.megaEuros.setVisibility(View.GONE);
        vista.megaCifra.setVisibility(existe ? View.VISIBLE : View.GONE);
        vista.aportes.setVisibility(existe ? View.VISIBLE : View.GONE);
        vista.sinMegahucha.setVisibility(existe ? View.GONE : View.VISIBLE);
        if (!existe) {
            estabaLlena = null;
            vista.tarro.poner(0, false);
            vista.megaNombre.setText(R.string.megahucha_titulo);
            vista.sinMegahucha.setText(modelo.adulto ? R.string.megahucha_sin_adulto : R.string.megahucha_sin_hijo);
            vista.tira.setContentDescription(vista.sinMegahucha.getText());
            if (modelo.adulto) {
                vista.megaPrincipal.setVisibility(View.VISIBLE);
                vista.megaPrincipal.setText(R.string.megahucha_crear_corto);
                LogoBellota.enBoton(vista.megaPrincipal, false);
                vista.megaPrincipal.setOnClickListener(v -> pedirMegahucha(null));
            }
            return;
        }
        vista.tarro.poner(m.porcentaje(), false);
        vista.megaNombre.setText(m.nombre);
        vista.megaCifra.setText(getString(R.string.megahucha_tira, Textos.numero(m.saldo), Textos.numero(m.meta)));
        LogoBellota.alLado(vista.megaCifra, true);
        int porEuro = Cambio.de(this);
        vista.megaEuros.setVisibility(porEuro > 0 ? View.VISIBLE : View.GONE);
        if (porEuro > 0) {
            vista.megaEuros.setText(getString(R.string.mega_respaldo, CampoEuros.euros(m.saldo, porEuro),
                    CampoEuros.euros(m.meta, porEuro)));
            Ayuda.marcar(vista.megaEuros, vista.megaEuros.getText());
        }
        vista.aportes.poner(m);
        vista.tira.setContentDescription(getString(R.string.megahucha_descripcion, m.nombre,
                Textos.monedas(this, m.saldo), Textos.monedas(this, m.meta)));
        if (Boolean.FALSE.equals(estabaLlena) && m.llena()) {
            Sonidos.tocar(this, Sonidos.APLAUSO);
            Confeti.lanzar(this);
            Dialogos.informar(this, getString(R.string.megahucha_titulo), getString(R.string.megahucha_llena_aviso));
        }
        estabaLlena = m.llena();
        if (modelo.adulto && !m.llena()) {
            // Mientras falta, el adulto puede poner bellotas respaldadas; usarla y cambiarla, al tocar la tira.
            vista.megaPrincipal.setVisibility(View.VISIBLE);
            vista.megaPrincipal.setText(R.string.megahucha_respaldar);
            LogoBellota.enBoton(vista.megaPrincipal, true);
            vista.megaPrincipal.setOnClickListener(v -> respaldar(m));
        } else if (modelo.adulto) {
            // Vacía no hay nada que usar: el botón es para cambiarla.
            vista.megaPrincipal.setVisibility(View.VISIBLE);
            vista.megaPrincipal.setText(m.saldo > 0 ? R.string.megahucha_usar : R.string.megahucha_cambiar);
            LogoBellota.enBoton(vista.megaPrincipal, false);
            vista.megaPrincipal.setOnClickListener(v -> {
                if (m.saldo > 0) {
                    usar(m);
                } else {
                    pedirMegahucha(m);
                }
            });
        } else if (!m.llena()) {
            vista.megaPrincipal.setVisibility(View.VISIBLE);
            vista.megaPrincipal.setText(R.string.megahucha_aportar);
            LogoBellota.enBoton(vista.megaPrincipal, true);
            vista.megaPrincipal.setOnClickListener(v -> aportar(m));
        }
    }

    /** Al tocar la tira: lo que lleva, lo que falta y quién ha puesto cuánto, con las acciones del rol. */
    private void detalle(Dto.Megahucha m) {
        if (m == null || !m.existe) {
            if (m != null && modelo.adulto) {
                pedirMegahucha(null);
            }
            return;
        }
        vista.tarro.agitar();
        MaterialAlertDialogBuilder d = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.megahucha_detalle_titulo, m.nombre))
                .setMessage(getString(R.string.megahucha_detalle, Textos.numero(m.saldo), Textos.numero(m.meta),
                        m.llena() ? getString(R.string.megahucha_llena)
                                : getString(R.string.megahucha_falta, Textos.monedas(this, m.meta - m.saldo)),
                        quien(m)))
                .setNegativeButton(R.string.cerrar, null);
        if (modelo.adulto) {
            d.setNeutralButton(R.string.megahucha_cambiar, (x, y) -> pedirMegahucha(m));
            if (m.saldo > 0) {
                d.setPositiveButton(R.string.megahucha_usar, (x, y) -> usar(m));
            }
        } else if (!m.llena()) {
            d.setPositiveButton(R.string.megahucha_aportar, (x, y) -> aportar(m));
        }
        d.show();
    }

    private void usar(Dto.Megahucha m) {
        Dialogos.confirmar(this, getString(R.string.megahucha_usar_pregunta),
                getString(R.string.megahucha_usar_explicacion, Textos.monedas(this, m.saldo), m.nombre),
                getString(R.string.megahucha_usar), modelo::usar);
    }

    private String quien(Dto.Megahucha m) {
        if (m.aportaciones.isEmpty()) {
            return getString(R.string.megahucha_nadie);
        }
        List<String> lineas = new ArrayList<>();
        for (Dto.AportacionMiembro a : m.aportaciones) {
            lineas.add(getString(a.respaldada ? R.string.megahucha_quien_respaldo : R.string.megahucha_quien,
                    a.nombre, Textos.monedas(this, a.total)));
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

    /**
     * El adulto pone bellotas nuevas desde el banco de la familia (V28): están respaldadas por su
     * dinero, que pagará cuando se use la megahucha.
     */
    private void respaldar(Dto.Megahucha m) {
        // Los euros ya salen en el doble campo de CampoEuros: no hace falta repetirlos debajo.
        Dialogos.pedirCantidad(this, getString(R.string.megahucha_respaldar_titulo, m.nombre),
                getString(R.string.megahucha_respaldar_explicacion), null,
                getString(R.string.megahucha_respaldar_boton), n -> modelo.aportar(n, x -> vista.tarro.agitar()),
                null, null);
    }

    /** Crear (m == null) o cambiar la megahucha. */
    private void pedirMegahucha(Dto.Megahucha m) {
        DialogoMegahuchaBinding d = DialogoMegahuchaBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoMeta);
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

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_cl_megahucha, R.id.tarro, R.id.sin_megahucha),
                new Guia.Paso(R.string.guia_cl_muro, R.id.mensajes, R.id.sin_mensajes),
                new Guia.Paso(R.string.guia_cl_frases, R.id.frases),
                new Guia.Paso(R.string.guia_cl_texto, R.id.texto)};
    }
}
