package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.databinding.ActivityFichaHijoBinding;
import es.upm.tfg.app.databinding.DialogoAjusteBinding;
import es.upm.tfg.app.databinding.DialogoAvatarBinding;
import es.upm.tfg.app.databinding.DialogoCodigoBinding;
import es.upm.tfg.app.databinding.DialogoPagaBinding;

/**
 * Ficha de un hijo para los padres (RF-25, RF-34): nivel y etapa, con la opción de fijar la etapa,
 * su paga (RF-11) y la lista de mecánicas. Al tocar una se puede dejar automática (por edad y nivel), adelantarla o
 * desactivarla. Las mecánicas que aún no existen en la app no se enseñan.
 */
public class FichaHijoActivity extends Pantalla {

    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";
    static final String EXTRA_AVATAR = "avatar";

    static void abrir(Activity desde, Dto.Miembro hijo) {
        desde.startActivity(new Intent(desde, FichaHijoActivity.class)
                .putExtra(EXTRA_HIJO, hijo.id)
                .putExtra(EXTRA_NOMBRE, hijo.nombre)
                .putExtra(EXTRA_AVATAR, hijo.avatar));
    }

    /** Mismo orden que las opciones del diálogo de ajuste. */
    private static final String[] AJUSTES = {"AUTOMATICA", "ACTIVADA", "DESACTIVADA"};
    /** El servidor pide al menos 3 letras de motivo en un ajuste manual. */
    private static final int MINIMO_CONCEPTO = 3;
    /** Tareas de hoy que se nombran en la ficha; del resto, solo cuántas son. */
    private static final int MAX_TAREAS = 6;

    private ActivityFichaHijoBinding vista;
    private FichaHijoViewModel modelo;
    private long hijoId;
    private String nombre;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        long hijo = getIntent().getLongExtra(EXTRA_HIJO, -1);
        if (Navegacion.app(this).almacen().sesion() == null || hijo < 0) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityFichaHijoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        hijoId = hijo;
        setTitle(nombre);

        modelo = new ViewModelProvider(this).get(FichaHijoViewModel.class);
        modelo.hijo(hijo, getIntent().getStringExtra(EXTRA_AVATAR));
        modelo.avatar().observe(this, a -> {
            vista.avatar.setImageResource(Avatares.dibujo(a));
            vista.avatar.setContentDescription(getString(R.string.avatar_de, nombre,
                    getResources().getStringArray(R.array.avatares)[Avatares.numero(a) - 1]));
        });
        modelo.codigo().observe(this, c -> {
            Dto.CodigoAcceso codigo = c.tomar();
            if (codigo != null) {
                DialogoCodigoBinding dialogo = DialogoCodigoBinding.inflate(getLayoutInflater());
                dialogo.codigo.setText(codigo.codigo);
                dialogo.mensaje.setText(getString(R.string.codigo_mensaje, Textos.hora(codigo.expiraEn)));
                new MaterialAlertDialogBuilder(this)
                        .setTitle(getString(R.string.codigo_titulo, nombre))
                        .setView(dialogo.getRoot())
                        .setPositiveButton(R.string.aceptar, null)
                        .show();
            }
        });
        vista.cambiarAvatar.setOnClickListener(v -> pedirAvatar());
        vista.avatar.setOnClickListener(v -> pedirAvatar());
        vista.vincular.setOnClickListener(v -> modelo.generarCodigo());
        vista.felicitar.setOnClickListener(v -> Felicitar.pedir(this, nombre, texto -> modelo.felicitar(texto,
                () -> {
                    Toast.makeText(this, getString(R.string.felicitacion_enviada, nombre), Toast.LENGTH_SHORT).show();
                    Felicitar.celebrarEnvio(this);
                })));
        AdaptadorTarjetas progreso = new AdaptadorTarjetas();
        AdaptadorTarjetas mecanicas = new AdaptadorTarjetas();
        vista.progreso.setLayoutManager(new LinearLayoutManager(this));
        vista.progreso.setAdapter(progreso);
        vista.mecanicas.setLayoutManager(new LinearLayoutManager(this));
        vista.mecanicas.setAdapter(mecanicas);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            List<Tarjeta> cabecera = new ArrayList<>();
            if (e.progreso != null) {
                // Primero lo del día a día (tareas, monedero, huchas) y luego el nivel y los ajustes.
                cabecera.add(tarjetaTareasHoy(e.tareasHoy));
                if (e.monedero != null) {
                    cabecera.add(tarjetaMonedero(e.monedero, e.movimientos));
                }
                cabecera.addAll(tarjetasHuchas(e.huchas));
                cabecera.add(tarjetaProgreso(e.progreso));
                cabecera.add(tarjetaPaga(e));
                cabecera.add(tarjetaNumeros());
                cabecera.add(tarjetaPresupuesto());
                cabecera.add(tarjetaRetos());
            }
            progreso.submitList(cabecera);
            mecanicas.submitList(tarjetasMecanicas(e.mecanicas));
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
                Toast.makeText(this, texto, Toast.LENGTH_LONG).show();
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

    private void pedirAvatar() {
        DialogoAvatarBinding d = DialogoAvatarBinding.inflate(getLayoutInflater());
        SelectorAvatar selector = new SelectorAvatar(d.avatares.rejilla, modelo.avatar().getValue());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cambiar_animal)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.aceptar, (x, y) -> modelo.cambiarAvatar(selector.codigo()))
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.ficha_hijo, menu);
        // Solo el administrador da de baja (el servidor lo exige: x-roles ADULTO_ADMIN).
        menu.findItem(R.id.baja).setVisible("ADULTO_ADMIN".equals(Navegacion.app(this).almacen().sesion().rol));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.ajustar) {
            pedirAjuste();
            return true;
        }
        if (item.getItemId() == R.id.baja) {
            confirmarBaja();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** Dar o quitar monedas a mano (un regalo, arreglar un error), siempre con un motivo. */
    private void pedirAjuste() {
        DialogoAjusteBinding d = DialogoAjusteBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoCantidad);
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.ajuste_titulo, nombre))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            long cantidad = Dialogos.numero(d.cantidad.getText());
            String concepto = AccesoAdultoActivity.texto(d.concepto.getText());
            d.campoCantidad.setError(cantidad > 0 ? null : getString(R.string.falta_cantidad));
            d.campoConcepto.setError(concepto.length() >= MINIMO_CONCEPTO ? null : getString(R.string.ajuste_falta_motivo));
            if (cantidad <= 0 || concepto.length() < MINIMO_CONCEPTO) {
                return false;
            }
            modelo.ajustar(d.sentido.getCheckedRadioButtonId() == R.id.quitar ? -cantidad : cantidad, concepto);
            return true;
        });
    }

    private void confirmarBaja() {
        Dialogos.confirmar(this, getString(R.string.baja_titulo, nombre), getString(R.string.baja_mensaje),
                getString(R.string.baja_boton), () -> modelo.darDeBaja(() -> {
                    Toast.makeText(this, getString(R.string.baja_hecha, nombre), Toast.LENGTH_LONG).show();
                    finish();
                }));
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    /** «10 de 14 hechas», la barra y cada tarea con cómo va: hecha, por revisar o sin hacer. */
    private Tarjeta tarjetaTareasHoy(List<Dto.Asignacion> tareas) {
        Tarjeta.Builder t = Tarjeta.de("hoy", getString(R.string.ficha_tareas_hoy))
                .iconoTenido(R.drawable.ic_nav_tareas, R.color.primario);
        if (tareas.isEmpty()) {
            return t.detalle(getString(R.string.tareas_hoy_nada)).crear();
        }
        int hechas = 0;
        StringBuilder lista = new StringBuilder();
        int mostradas = 0;
        for (Dto.Asignacion a : tareas) {
            boolean aprobada = "APROBADA".equals(a.estado);
            boolean entregada = "HECHA".equals(a.estado);
            if (aprobada || entregada) {
                hechas++;
            }
            if (mostradas < MAX_TAREAS) {
                lista.append(lista.length() == 0 ? "" : "\n").append(getString(aprobada ? R.string.ficha_tarea_aprobada
                        : entregada ? R.string.ficha_tarea_por_revisar : R.string.ficha_tarea_sin_hacer, a.titulo));
                mostradas++;
            }
        }
        if (tareas.size() > MAX_TAREAS) {
            int resto = tareas.size() - MAX_TAREAS;
            lista.append("\n").append(getResources().getQuantityString(R.plurals.ficha_y_mas, resto, resto));
        }
        return t.cifra(getString(R.string.ficha_hoy_cifra, hechas, tareas.size()))
                .detalle(lista.toString())
                .progreso(100 * hechas / tareas.size())
                .crear();
    }

    /** Sus bellotas, lo que son en euros y lo último que ha entrado y salido del monedero. */
    private Tarjeta tarjetaMonedero(Dto.Cuenta monedero, List<Dto.Movimiento> movimientos) {
        StringBuilder detalle = new StringBuilder(getString(R.string.ficha_son_euros,
                CampoEuros.euros(monedero.saldo, Cambio.de(this))));
        if (!movimientos.isEmpty()) {
            detalle.append("\n\n").append(getString(R.string.ficha_ultimos));
            for (Dto.Movimiento m : movimientos) {
                boolean entra = "ENTRADA".equals(m.sentido);
                detalle.append("\n").append(getString(entra ? R.string.ficha_entra : R.string.ficha_sale, m.cantidad,
                        m.concepto == null ? "" : m.concepto));
            }
        }
        return Tarjeta.de("monedero", getString(R.string.panel_monedero))
                .cifraBellotas(String.valueOf(monedero.saldo))
                .icono(R.drawable.ic_bellota)
                .detalle(detalle.toString())
                .crear();
    }

    /** Cada hucha con su tarro y lo que lleva de la meta. */
    private List<Tarjeta> tarjetasHuchas(List<Dto.Cuenta> huchas) {
        List<Tarjeta> r = new ArrayList<>();
        for (Dto.Cuenta h : huchas) {
            long meta = h.meta == null ? 0 : h.meta;
            Tarjeta.Builder t = Tarjeta.de("hucha-" + h.id, getString(R.string.ficha_hucha, h.nombre))
                    .estiloTarro(h.icono);
            if (meta > 0) {
                int lleno = Finanzas.porcentaje(h.saldo, meta);
                t.cifraBellotas(getString(R.string.de_meta, h.saldo, meta))
                        .tarro(lleno, h.bloqueadaHasta != null, getString(R.string.tarro_descripcion, h.nombre, lleno), null)
                        .detalle(getString(R.string.vale_euros, CampoEuros.euros(h.saldo, Cambio.de(this)),
                                CampoEuros.euros(meta, Cambio.de(this))));
            } else {
                t.cifraBellotas(String.valueOf(h.saldo))
                        .tarro(0, h.bloqueadaHasta != null, getString(R.string.tarro_descripcion, h.nombre, 0), null);
            }
            r.add(t.crear());
        }
        return r;
    }

    private Tarjeta tarjetaProgreso(Dto.Progreso p) {
        String etapa = getString(p.etapaFijada == null ? R.string.etapa_automatica : R.string.etapa_fijada,
                p.etapa, p.nombreEtapa);
        int medallas = 0;
        int total = p.logros == null ? 0 : p.logros.size();
        if (p.logros != null) {
            for (Dto.LogroConseguido l : p.logros) {
                if (l.conseguidoEn != null) {
                    medallas++;
                }
            }
        }
        return Tarjeta.de("progreso", getString(R.string.nivel_n, p.nivel))
                .cifraXp(getResources().getQuantityString(R.plurals.puntos_xp, p.experiencia, p.experiencia))
                .detalle(etapa + "\n" + getString(R.string.logros_cuenta_ficha, medallas, total))
                .progreso(p.porcentajeNivel())
                .principal(getString(R.string.cambiar_etapa), () -> pedirEtapa(p), true)
                .secundaria(getString(R.string.ver_logros), () -> startActivity(new Intent(this, LogrosActivity.class)
                        .putExtra(LogrosActivity.EXTRA_HIJO, hijoId)
                        .putExtra(LogrosActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    /** «100 monedas cada semana · Los lunes, 30 a la hucha Bici · Próxima: lunes 15/12». */
    private Tarjeta tarjetaPaga(FichaHijoViewModel.Estado e) {
        Dto.ReglaPaga p = e.paga;
        Tarjeta.Builder t = Tarjeta.de("paga", getString(R.string.paga));
        if (p == null) {
            return t.detalle(getString(R.string.paga_sin)).principal(getString(R.string.paga_poner), () -> pedirPaga(e), true)
                    .crear();
        }
        boolean mensual = "MENSUAL".equals(p.periodicidad);
        StringBuilder detalle = new StringBuilder(diaDePaga(p));
        long ahorro = Finanzas.ahorroDePaga(p.cantidad, p.ahorro());
        String hucha = e.nombreHucha(p.huchaDestinoId);
        if (ahorro > 0 && hucha != null) {
            detalle.append('\n').append(getString(R.string.paga_a_la_hucha, Textos.monedas(this, ahorro), hucha));
        }
        if (Boolean.TRUE.equals(p.activa) && p.proximaPaga != null) {
            detalle.append('\n').append(getString(R.string.paga_proxima, Textos.dia(p.proximaPaga)));
        }
        return t.cifra(getString(mensual ? R.string.paga_cada_mes : R.string.paga_cada_semana,
                        Textos.monedas(this, p.cantidad)))
                .detalle(detalle.toString())
                .principal(getString(R.string.cambiar), () -> pedirPaga(e), true)
                .secundaria(getString(R.string.paga_quitar), this::confirmarQuitarPaga)
                .crear();
    }

    private String diaDePaga(Dto.ReglaPaga p) {
        if ("MENSUAL".equals(p.periodicidad)) {
            return getString(R.string.paga_dia_mes, p.dia);
        }
        return getString(R.string.paga_dia_semana, getResources().getStringArray(R.array.dias_semana)[p.dia - 1]);
    }

    private void confirmarQuitarPaga() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.paga_quitar)
                .setMessage(getString(R.string.paga_quitar_mensaje, nombre))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.paga_quitar, (d, w) -> modelo.quitarPaga())
                .show();
    }

    /**
     * Cantidad, cada cuánto y qué día, y qué parte va a una hucha, con un ejemplo en vivo de cómo
     * se reparte. Sin huchas no se puede apartar nada.
     */
    private void pedirPaga(FichaHijoViewModel.Estado e) {
        DialogoPagaBinding d = DialogoPagaBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoCantidad);
        Dto.ReglaPaga actual = e.paga;
        String[] semana = getResources().getStringArray(R.array.dias_semana);
        String[] mes = new String[28];
        for (int i = 0; i < mes.length; i++) {
            mes[i] = String.valueOf(i + 1);
        }
        int[] diaElegido = {actual == null ? 1 : actual.dia};
        Runnable ponerDias = () -> {
            boolean mensual = d.periodicidad.getCheckedRadioButtonId() == R.id.mensual;
            String[] dias = mensual ? mes : semana;
            d.dia.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, dias));
            d.dia.setSelection(Math.min(diaElegido[0], dias.length) - 1);
        };
        List<Dto.Cuenta> huchas = e.huchas;
        for (Dto.Cuenta h : huchas) {
            Chips.opcion(d.hucha, h.nombre, h.id, Iconos.dibujo(h.icono, null));
        }
        if (!huchas.isEmpty()) {
            Chips.marcar(d.hucha, huchas.get(0).id);
        }
        if (actual != null) {
            d.cantidad.setText(String.valueOf(actual.cantidad));
            d.periodicidad.check("MENSUAL".equals(actual.periodicidad) ? R.id.mensual : R.id.semanal);
            if (actual.huchaDestinoId != null) {
                Chips.marcar(d.hucha, actual.huchaDestinoId);
            }
            d.ahorro.setValue(huchas.isEmpty() ? 0 : Math.round(actual.ahorro() / 10f) * 10);
        }
        ponerDias.run();
        d.ahorro.setEnabled(!huchas.isEmpty());
        d.hucha.setVisibility(huchas.isEmpty() ? View.GONE : View.VISIBLE);
        Runnable ejemplo = () -> {
            int porcentaje = (int) d.ahorro.getValue();
            d.textoAhorro.setText(huchas.isEmpty() ? getString(R.string.paga_sin_huchas)
                    : getString(R.string.paga_ahorro, porcentaje));
            long cantidad = numero(AccesoAdultoActivity.texto(d.cantidad.getText()));
            if (cantidad <= 0) {
                d.ejemplo.setText(null);
                return;
            }
            long ahorro = Finanzas.ahorroDePaga(cantidad, porcentaje);
            d.ejemplo.setText(ahorro == 0 ? getString(R.string.paga_ejemplo_sin_ahorro, Textos.monedas(this, cantidad))
                    : getString(R.string.paga_ejemplo, Textos.monedas(this, cantidad - ahorro),
                            Textos.monedas(this, ahorro)));
        };
        ejemplo.run();
        d.periodicidad.setOnCheckedChangeListener((g, id) -> ponerDias.run());
        d.dia.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> padre, View v, int posicion, long id) {
                diaElegido[0] = posicion + 1;
            }

            @Override
            public void onNothingSelected(AdapterView<?> padre) {
            }
        });
        d.ahorro.addOnChangeListener((s, valor, delUsuario) -> ejemplo.run());
        d.cantidad.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                ejemplo.run();
            }
        });
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.paga_de, nombre))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            long cantidad = numero(AccesoAdultoActivity.texto(d.cantidad.getText()));
            d.campoCantidad.setError(cantidad > 0 ? null : getString(R.string.paga_cantidad_invalida));
            if (cantidad <= 0) {
                return false;
            }
            int porcentaje = huchas.isEmpty() ? 0 : (int) d.ahorro.getValue();
            Long hucha = porcentaje == 0 ? null : Chips.elegido(d.hucha);
            boolean mensual = d.periodicidad.getCheckedRadioButtonId() == R.id.mensual;
            modelo.configurarPaga(new Dto.ReglaPaga(cantidad, mensual ? "MENSUAL" : "SEMANAL",
                    d.dia.getSelectedItemPosition() + 1, porcentaje, hucha));
            return true;
        });
    }

    private static long numero(String texto) {
        try {
            return texto == null ? -1 : Long.parseLong(texto.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private Tarjeta tarjetaRetos() {
        return Tarjeta.de("retos", getString(R.string.titulo_retos))
                .detalle(getString(R.string.retos_ficha))
                .alPulsar(() -> startActivity(new Intent(this, RetosActivity.class)
                        .putExtra(RetosActivity.EXTRA_HIJO, hijoId)
                        .putExtra(RetosActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    private Tarjeta tarjetaPresupuesto() {
        return Tarjeta.de("presupuesto", getString(R.string.titulo_presupuesto))
                .detalle(getString(R.string.presupuesto_ficha))
                .alPulsar(() -> startActivity(new Intent(this, PresupuestoActivity.class)
                        .putExtra(PresupuestoActivity.EXTRA_HIJO, hijoId)
                        .putExtra(PresupuestoActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    private Tarjeta tarjetaNumeros() {
        return Tarjeta.de("numeros", getString(R.string.sus_numeros))
                .detalle(getString(R.string.sus_numeros_explicacion))
                .alPulsar(() -> startActivity(new Intent(this, EstadisticasActivity.class)
                        .putExtra(EstadisticasActivity.EXTRA_HIJO, hijoId)
                        .putExtra(EstadisticasActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    /** «Lo que aprende: Gratificación diferida» (con su «?»), salvo si solo repite el nombre. */
    private String concepto(Dto.MecanicaMiembro m) {
        if (m.concepto == null || m.nombre.toLowerCase(Locale.ROOT).contains(m.concepto.toLowerCase(Locale.ROOT))) {
            return "";
        }
        return getString(R.string.mecanica_aprende, m.concepto) + "\n";
    }

    private List<Tarjeta> tarjetasMecanicas(List<Dto.MecanicaMiembro> lista) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        for (Dto.MecanicaMiembro m : lista) {
            if (!m.disponible()) {
                continue;
            }
            // Lo que ya tiene, con un visto; lo que aún no, en gris con candado.
            boolean abierta = m.desbloqueada() && !"DESACTIVADA".equals(m.ajuste);
            tarjetas.add(Tarjeta.de(m.codigo, m.nombre)
                    .iconoTenido(abierta ? R.drawable.ic_hecho : R.drawable.ic_candado,
                            abierta ? R.color.bien : R.color.bloqueado)
                    .cifra(textoAjuste(m.ajuste))
                    .detalle(concepto(m) + textoEstado(m))
                    .alPulsar(() -> pedirAjuste(m))
                    .crear());
        }
        return tarjetas;
    }

    private String textoEstado(Dto.MecanicaMiembro m) {
        if ("DESACTIVADA".equals(m.ajuste)) {
            return getString(R.string.mecanica_desactivada);
        }
        if (m.desbloqueada()) {
            return getString(R.string.mecanica_desbloqueada);
        }
        return getString(R.string.mecanica_bloqueada, m.desbloqueo);
    }

    private String textoAjuste(String ajuste) {
        if ("ACTIVADA".equals(ajuste)) {
            return getString(R.string.ajuste_activada);
        }
        if ("DESACTIVADA".equals(ajuste)) {
            return getString(R.string.ajuste_desactivada);
        }
        return getString(R.string.ajuste_automatica);
    }

    private void pedirAjuste(Dto.MecanicaMiembro m) {
        int actual = 0;
        for (int i = 0; i < AJUSTES.length; i++) {
            if (AJUSTES[i].equals(m.ajuste)) {
                actual = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(m.nombre)
                .setSingleChoiceItems(R.array.opciones_ajuste, actual, (d, i) -> {
                    d.dismiss();
                    if (!AJUSTES[i].equals(m.ajuste)) {
                        modelo.ajustar(m, AJUSTES[i]);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /** Opción 0 = automática; las demás, la etapa 1 a 5. */
    private void pedirEtapa(Dto.Progreso p) {
        int actual = p.etapaFijada == null ? 0 : p.etapaFijada;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cambiar_etapa)
                .setSingleChoiceItems(R.array.opciones_etapa, actual, (d, i) -> {
                    d.dismiss();
                    if (i != actual) {
                        modelo.fijarEtapa(i == 0 ? null : i);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_fi_vincular, R.id.vincular),
                new Guia.Paso(R.string.guia_fi_felicitar, R.id.felicitar),
                new Guia.Paso(R.string.guia_fi_progreso, R.id.progreso),
                new Guia.Paso(R.string.guia_fi_mecanicas, R.id.mecanicas)};
    }
}
