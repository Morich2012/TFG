package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Ritmos;
import es.upm.tfg.app.databinding.ActivityHuchasBinding;
import es.upm.tfg.app.databinding.DialogoBloqueoBinding;
import es.upm.tfg.app.databinding.DialogoHuchaBinding;
import es.upm.tfg.app.databinding.DialogoSimuladorBinding;

/**
 * Huchas del hijo (RF-18, RF-19). Cada hucha enseña cuánto le falta para su meta y, si la familia
 * tiene interés, cuánto tendría si no la toca durante diez periodos, comparando interés simple y
 * compuesto: la idea es que vea que el tiempo hace crecer el dinero.
 */
public class HuchasActivity extends Pantalla {

    /** Periodos de la proyección que se enseña en cada hucha. */
    private static final int PERIODOS = 10;
    /** Tope de la barra del simulador, para que se pueda mover con el dedo. */
    private static final int MAXIMO_SIMULADOR = 100;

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
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_huchas);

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
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            // La primera vez, hasta que llegan los datos, no se enseña «0 bellotas» ni «sin interés»;
            // luego sale todo junto.
            Animar.revelar((View) vista.monedero.getRoot().getParent(), modelo.conDatos() || e.error != null);
            Monedero.pintar(vista.monedero, e.saldo, e.monedasPorEuro,
                    !e.cargando && e.error == null ? modelo.familiaId + "-" + modelo.miembroId : null);
            Ayuda.marcar(vista.interes, textoInteres(e));
            huchas.submitList(tarjetas(e), () -> bajarHastaLaNueva(e));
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
        modelo.llena().observe(this, u -> {
            Dto.Cuenta h = u.tomar();
            if (h != null) {
                // Se apunta antes de enseñarla, para que el Inicio no la celebre otra vez.
                Celebracion.apuntarHuchaLlena(this, modelo.familiaId, modelo.miembroId, h.id);
                Celebracion.huchaLlena(this, modelo.familiaId, h, Ardilla.dibujo(), 0, () -> { });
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_huchas);
        modelo.cargar();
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

    /** La hucha que acaba de crear desde la tienda («Ahorrar para esto»), para enseñársela al llegar. */
    private static Long porMostrar;

    static void mostrarAlLlegar(long huchaId) {
        porMostrar = huchaId;
    }

    private void bajarHastaLaNueva(HuchasViewModel.Estado e) {
        if (porMostrar == null || e.cargando) {
            return;
        }
        for (int i = 0; i < e.huchas.size(); i++) {
            if (e.huchas.get(i).id == porMostrar) {
                porMostrar = null;
                int posicion = i;
                vista.huchas.post(() -> {
                    View tarjeta = vista.huchas.getLayoutManager() == null ? null
                            : vista.huchas.getLayoutManager().findViewByPosition(posicion);
                    if (tarjeta != null) {
                        vista.desplazable.smoothScrollTo(0, vista.huchas.getTop() + tarjeta.getTop());
                    }
                });
                return;
            }
        }
    }

    private List<Tarjeta> tarjetas(HuchasViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Cuenta h : e.huchas) {
            long meta = h.meta == null ? 0 : h.meta;
            StringBuilder detalle = new StringBuilder();
            if (h.solidaria()) {
                detalle.append(getString(R.string.solidaria_para, h.causa)).append('\n');
                Dto.Donacion d = e.donaciones.get(h.id);
                if (d != null) {
                    detalle.append(donacion(d)).append('\n');
                }
            }
            detalle.append(h.saldo >= meta ? getString(R.string.meta_conseguida)
                    : getString(R.string.te_faltan, Textos.faltan(this, meta - h.saldo)));
            if (e.monedasPorEuro > 0) {
                detalle.append('\n').append(getString(R.string.vale_euros, CampoEuros.euros(h.saldo, e.monedasPorEuro),
                        CampoEuros.euros(meta, e.monedasPorEuro)));
            }
            if (h.interesGenerado > 0) {
                detalle.append('\n').append(getString(R.string.interes_ganado, Textos.monedas(this, h.interesGenerado)));
            }
            if (e.hayInteres() && h.saldo > 0) {
                Dto.ReglaInteres r = e.interes;
                boolean compuesto = "COMPUESTO".equals(r.modalidad);
                long tras = Finanzas.saldoTras(h.saldo, h.interesGenerado, r.tipoPb, compuesto, PERIODOS);
                long conCompuesto = Finanzas.saldoTras(h.saldo, h.interesGenerado, r.tipoPb, true, PERIODOS);
                if (conCompuesto == h.saldo) {
                    // Con tan poco, el interés redondea a 0: mejor explicar cuánto hace falta que proyectar «35 → 35».
                    detalle.append('\n').append(getString(R.string.interes_aun_cero,
                            Textos.monedas(this, Finanzas.minimoParaInteres(r.tipoPb))));
                } else {
                    detalle.append('\n').append(getString(R.string.proyeccion, periodo(r, PERIODOS), Textos.monedas(this, tras)));
                    if (!compuesto) {
                        detalle.append(' ').append(getString(R.string.proyeccion_compuesto, conCompuesto));
                    }
                    if (h.saldo < meta) {
                        int n = Finanzas.periodosHastaMeta(h.saldo, h.interesGenerado, meta, r.tipoPb, compuesto);
                        detalle.append('\n').append(n > 0 ? getString(R.string.solo_interes_meta, periodo(r, n))
                                : getString(R.string.solo_interes_no_llega));
                    }
                }
            }
            boolean bloqueable = h.bloqueadaHasta == null && e.puedeBloquear && h.saldo > 0;
            if (h.bloqueadaHasta != null) {
                detalle.append('\n').append(getString(R.string.bloqueada_hasta, Textos.dia(h.bloqueadaHasta),
                        Textos.monedas(this, h.bonificacionPrometida == null ? 0 : h.bonificacionPrometida)));
            }
            int lleno = Finanzas.porcentaje(h.saldo, meta);
            double ritmo = e.ritmos.containsKey(h.id) ? e.ritmos.get(h.id) : 0;
            String descripcion = getString(R.string.tarro_descripcion, h.nombre, lleno);
            Tarjeta.Builder tarjeta = Tarjeta.de("h" + h.id, h.nombre)
                    .cifraBellotas(getString(R.string.de_meta, h.saldo, meta))
                    .estiloTarro(h.icono)
                    .botonesBellota()
                    .tarro(lleno, h.bloqueadaHasta != null,
                            h.saldo < meta ? getString(R.string.tarro_toca, descripcion) : descripcion,
                            h.saldo < meta ? () -> simular(h, meta, ritmo) : null)
                    .ardilla(estimacion(h.saldo, meta, ritmo, e.conPaga.contains(h.id)))
                    .detalle(detalle.toString())
                    .principal(getString(R.string.meter), () -> pedirAportacion(h, e.saldo), e.saldo > 0);
            if (bloqueable) {
                // Bloquear va en su propio botón, con el candado: tocar la hucha solo cambia su nombre o meta.
                tarjeta.extra(getString(R.string.bloquear_boton), R.drawable.ic_candado,
                        () -> pedirBloqueo(h, e.bloqueoPbSemanal));
            }
            if (h.solidaria()) {
                // En la solidaria lo normal es donar; sacar queda en el menú de la tarjeta.
                tarjeta.secundaria(getString(R.string.donar), () -> pedirDonacion(h, e.monedasPorEuro))
                        .alPulsar(() -> elegir(h));
            } else {
                tarjeta.secundaria(getString(R.string.sacar), () -> pedirRetirada(h))
                        .alPulsar(() -> pedirHucha(h));
            }
            lista.add(tarjeta.crear());
        }
        return lista;
    }

    /** Lo que dice la ardilla junto al tarro: cuándo lo llenará a su ritmo. */
    private String estimacion(long saldo, long meta, double ritmo, boolean dePaga) {
        long faltan = meta - saldo;
        if (faltan <= 0) {
            return getString(R.string.tarro_lleno);
        }
        // Se calcula con las monedas enteras que se enseñan, para que cuadre con el simulador.
        long porSemana = ritmo > 0 ? Math.max(1, Math.round(ritmo)) : 0;
        int semanas = Ritmos.semanasHasta(faltan, porSemana);
        if (semanas < 0) {
            return getString(R.string.tarro_sin_ritmo);
        }
        if (semanas > Ritmos.SEMANAS_MAXIMAS) {
            return getString(R.string.tarro_lejos);
        }
        return getString(dePaga ? R.string.tarro_ritmo_paga : R.string.tarro_ritmo,
                Textos.monedas(this, porSemana), cuando(semanas));
    }

    /** «3 semanas, hacia el 10 de enero». */
    private String cuando(int semanas) {
        return getString(R.string.semanas_y_fecha, getResources().getQuantityString(R.plurals.semanas, semanas, semanas),
                Textos.diaLargo(LocalDate.now().plusWeeks(semanas)));
    }

    /** «¿Y si meto...?»: cuánto tardaría metiendo otra cantidad cada semana. */
    private void simular(Dto.Cuenta h, long meta, double ritmo) {
        long faltan = meta - h.saldo;
        DialogoSimuladorBinding d = DialogoSimuladorBinding.inflate(getLayoutInflater());
        int maximo = (int) Math.max(2, Math.min(faltan, MAXIMO_SIMULADOR));
        d.cantidad.setValueTo(maximo);
        long inicial = ritmo >= 1 ? Math.round(ritmo) : Math.min(5, maximo);
        d.cantidad.setValue(Math.max(1, Math.min(maximo, inicial)));
        Ayuda.marcar(d.explicacion, getString(R.string.simulador_explicacion, Textos.faltan(this, faltan), h.nombre));
        Runnable pintar = () -> {
            int porSemana = Math.round(d.cantidad.getValue());
            d.porSemana.setText(getString(R.string.simulador_por_semana, Textos.monedas(this, porSemana)));
            Ayuda.marcar(d.resultado, getString(R.string.simulador_resultado, Textos.monedas(this, porSemana),
                    cuando(Ritmos.semanasHasta(faltan, porSemana))));
        };
        d.cantidad.addOnChangeListener((s, v, delUsuario) -> pintar.run());
        pintar.run();
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.simulador_titulo)
                .setView(d.getRoot())
                .setPositiveButton(R.string.aceptar, null)
                .show();
    }

    /** Nueva hucha, o cambiar el nombre o la meta de {@code existente}. */
    private void pedirHucha(Dto.Cuenta existente) {
        DialogoHuchaBinding d = DialogoHuchaBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoMeta);
        String[] estilo = personalizar(d, existente);
        if (existente != null) {
            d.nombre.setText(existente.nombre);
            d.meta.setText(existente.meta == null ? "" : String.valueOf(existente.meta));
        } else if (modelo.estado().getValue().puedeDonar) {
            d.solidaria.setVisibility(View.VISIBLE);
            d.solidaria.setOnCheckedChangeListener((b, marcada) ->
                    d.campoCausa.setVisibility(marcada ? View.VISIBLE : View.GONE));
        }
        // Con la personalización ya no cabe en pantallas pequeñas: se desplaza.
        androidx.core.widget.NestedScrollView desplazable = new androidx.core.widget.NestedScrollView(this);
        desplazable.addView(d.getRoot());
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.nueva_hucha : R.string.editar_hucha)
                .setView(desplazable)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(existente == null ? R.string.crear : R.string.guardar, null);
        androidx.appcompat.app.AlertDialog abierto = dialogo.show();
        if (existente != null) {
            d.eliminar.setVisibility(View.VISIBLE);
            d.eliminar.setOnClickListener(v -> {
                abierto.dismiss();
                confirmarEliminar(existente);
            });
        }
        Dialogos.aceptarSiValido(abierto, () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            long meta = Dialogos.numero(d.meta.getText());
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoMeta.setError(meta > 0 ? null : getString(R.string.falta_cantidad));
            String causa = d.solidaria.isChecked() ? AccesoAdultoActivity.texto(d.causa.getText()) : null;
            d.campoCausa.setError(causa != null && causa.isEmpty() ? getString(R.string.falta_causa) : null);
            if (nombre.isEmpty() || meta <= 0 || causa != null && causa.isEmpty()) {
                return false;
            }
            String icono = new EstiloHucha(estilo[0], estilo[1]).icono();
            if (existente != null) {
                boolean mismoEstilo = icono.equals(EstiloHucha.de(existente.icono).icono());
                modelo.editar(existente, nombre.equals(existente.nombre) ? null : nombre,
                        existente.meta != null && meta == existente.meta ? null : meta,
                        mismoEstilo ? null : icono);
                return true;
            }
            modelo.crear(nombre, meta, causa, new EstiloHucha(estilo[0], estilo[1]).personalizada() ? icono : null);
            return true;
        });
    }

    private void pedirAportacion(Dto.Cuenta h, long saldo) {
        Dialogos.pedirCantidad(this, getString(R.string.meter_en, h.nombre),
                getString(R.string.tienes_en_monedero, Textos.monedas(this, saldo)),
                n -> n > saldo ? getString(R.string.te_faltan, Textos.faltan(this, n - saldo))
                        : Textos.quedarian(this, saldo - n),
                getString(R.string.meter), n -> modelo.aportar(h, n), null, null);
    }

    /** Si la hucha está bloqueada, antes de sacar se avisa de que se pierde el premio. */
    private void pedirRetirada(Dto.Cuenta h) {
        boolean bloqueada = h.bloqueadaHasta != null;
        String premio = Textos.monedas(this, h.bonificacionPrometida == null ? 0 : h.bonificacionPrometida);
        Runnable pedir = () -> Dialogos.pedirCantidad(this, getString(R.string.sacar_de, h.nombre),
                getString(R.string.sacar_explicacion, Textos.monedas(this, h.saldo)), null,
                getString(R.string.sacar), n -> modelo.retirar(h, n, bloqueada),
                getString(R.string.cerrar_hucha), () -> confirmarEliminar(h));
        if (bloqueada) {
            Dialogos.confirmar(this, getString(R.string.sacar_bloqueada_titulo),
                    getString(R.string.sacar_bloqueada, Textos.dia(h.bloqueadaHasta), premio),
                    getString(R.string.sacar_igualmente), pedir);
        } else {
            pedir.run();
        }
    }

    /** Eliminar la hucha, avisando de que sus bellotas vuelven al monedero (y del premio, si está bloqueada). */
    private void confirmarEliminar(Dto.Cuenta h) {
        boolean bloqueada = h.bloqueadaHasta != null;
        String premio = Textos.monedas(this, h.bonificacionPrometida == null ? 0 : h.bonificacionPrometida);
        Dialogos.confirmar(this, getString(R.string.cerrar_hucha_titulo, h.nombre),
                getString(R.string.cerrar_hucha_mensaje, Textos.monedas(this, h.saldo))
                        + (bloqueada ? "\n\n" + getString(R.string.perder_premio, premio) : ""),
                getString(R.string.cerrar_hucha), () -> modelo.cerrar(h));
    }

    /**
     * Rellena la fila de colores y la de dibujos del diálogo; el tarro de muestra cambia al tocarlos.
     * Devuelve lo elegido: [dibujo (o null), color].
     */
    private String[] personalizar(DialogoHuchaBinding d, @androidx.annotation.Nullable Dto.Cuenta existente) {
        EstiloHucha previo = EstiloHucha.de(existente == null ? null : existente.icono);
        String[] elegido = {previo.dibujo, previo.color};
        long meta = existente == null || existente.meta == null ? 0 : existente.meta;
        d.muestra.poner(existente == null ? 35 : Math.max(10, Finanzas.porcentaje(existente.saldo, meta)), false);
        float dp = getResources().getDisplayMetrics().density;
        List<View> colores = new ArrayList<>();
        List<View> dibujos = new ArrayList<>();
        Runnable pintar = () -> {
            d.muestra.estilo(new EstiloHucha(elegido[0], elegido[1]).icono());
            for (int i = 0; i < colores.size(); i++) {
                android.graphics.drawable.GradientDrawable g = (android.graphics.drawable.GradientDrawable) colores.get(i).getBackground();
                boolean si = EstiloHucha.COLORES[i].equals(elegido[1]);
                g.setStroke(Math.round((si ? 4 : 0) * dp), androidx.core.content.ContextCompat.getColor(this, R.color.tinta));
                colores.get(i).setSelected(si);
            }
            for (int i = 0; i < dibujos.size(); i++) {
                String valor = i == 0 ? null : EstiloHucha.DIBUJOS[i - 1];
                boolean si = java.util.Objects.equals(valor, elegido[0]);
                dibujos.get(i).setBackgroundResource(si ? R.drawable.fondo_dibujo_elegido : 0);
                dibujos.get(i).setSelected(si);
            }
        };
        for (String clave : EstiloHucha.COLORES) {
            View c = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(EstiloHucha.colorTapa(clave));
            c.setBackground(g);
            c.setContentDescription(getString(R.string.hucha_color, clave));
            c.setOnClickListener(v -> {
                elegido[1] = clave;
                Sonidos.tocar(this, Sonidos.POP);
                pintar.run();
            });
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    Math.round(40 * dp), Math.round(40 * dp));
            lp.setMarginEnd(Math.round(12 * dp));
            d.colores.addView(c, lp);
            colores.add(c);
        }
        for (int i = 0; i <= EstiloHucha.DIBUJOS.length; i++) {
            String valor = i == 0 ? null : EstiloHucha.DIBUJOS[i - 1];
            android.widget.TextView t = new android.widget.TextView(this);
            t.setText(valor == null ? "∅" : valor);
            t.setTextSize(24);
            t.setGravity(android.view.Gravity.CENTER);
            t.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.tinta_suave));
            t.setContentDescription(valor == null ? getString(R.string.hucha_sin_dibujo) : getString(R.string.hucha_dibujo, valor));
            t.setOnClickListener(v -> {
                elegido[0] = valor;
                Sonidos.tocar(this, Sonidos.POP);
                pintar.run();
            });
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    Math.round(48 * dp), Math.round(48 * dp));
            lp.setMarginEnd(Math.round(4 * dp));
            d.dibujos.addView(t, lp);
            dibujos.add(t);
        }
        pintar.run();
        return elegido;
    }

    /** Al tocar una hucha: bloquearla (si se puede), sacar (si es solidaria) o editarla. */
    private void elegir(Dto.Cuenta h) {
        List<CharSequence> opciones = new ArrayList<>();
        List<Runnable> acciones = new ArrayList<>();
        opciones.add(getString(R.string.sacar_o_cerrar));
        acciones.add(() -> pedirRetirada(h));
        opciones.add(getString(R.string.editar_hucha));
        acciones.add(() -> pedirHucha(h));
        new MaterialAlertDialogBuilder(this)
                .setTitle(h.nombre)
                .setItems(opciones.toArray(new CharSequence[0]), (d, i) -> acciones.get(i).run())
                .show();
    }

    /** La última donación: si los padres aún tienen que entregarla o cuánto pusieron ellos. */
    private String donacion(Dto.Donacion d) {
        if (!"ENTREGADA".equals(d.estado)) {
            return getString(R.string.donacion_pendiente, Finanzas.euros(d.importeCentimos));
        }
        long familia = d.aportacionFamiliaCentimos == null ? 0 : d.aportacionFamiliaCentimos;
        return familia > 0
                ? getString(R.string.donacion_duplicada, Finanzas.euros(d.importeCentimos), Finanzas.euros(familia),
                        Finanzas.euros(d.importeCentimos + familia))
                : getString(R.string.donacion_entregada, Finanzas.euros(d.importeCentimos));
    }

    /** Donar de una hucha solidaria, viendo cuántos euros son. */
    private void pedirDonacion(Dto.Cuenta h, int monedasPorEuro) {
        Dialogos.pedirCantidad(this, getString(R.string.donar_de, h.nombre),
                getString(R.string.donar_explicacion, Textos.monedas(this, h.saldo), h.causa),
                n -> {
                    if (n > h.saldo) {
                        return getString(R.string.te_faltan, Textos.faltan(this, n - h.saldo));
                    }
                    long centimos = Finanzas.centimos(n, monedasPorEuro);
                    return centimos < 0 ? getString(R.string.donar_no_exacto)
                            : getString(R.string.donar_ayuda, Finanzas.euros(centimos), h.causa);
                },
                getString(R.string.donar), n -> modelo.donar(h, n), null, null);
    }

    /**
     * Bloquear de 1 a 26 semanas, viendo en vivo la fecha y el premio (la misma cuenta que el
     * servidor). Si la hucha tiene fecha objetivo, empieza en ella.
     */
    private void pedirBloqueo(Dto.Cuenta h, int pbSemanal) {
        DialogoBloqueoBinding d = DialogoBloqueoBinding.inflate(getLayoutInflater());
        LocalDate hoy = LocalDate.now();
        int inicial = 4;
        if (h.fechaObjetivo != null) {
            long hasta = ChronoUnit.DAYS.between(hoy, LocalDate.parse(h.fechaObjetivo)) / 7;
            if (hasta >= 1 && hasta <= Finanzas.SEMANAS_BLOQUEO_MAXIMO) {
                inicial = (int) hasta;
            }
        }
        Ayuda.marcar(d.explicacion, pbSemanal > 0
                ? getString(R.string.bloqueo_explicacion, Finanzas.tipo(pbSemanal), Textos.monedas(this, h.saldo))
                : getString(R.string.bloqueo_sin_premio));
        d.porQue.setText(R.string.bloqueo_por_que);
        Runnable resumen = () -> {
            int semanas = (int) d.semanas.getValue();
            Ayuda.marcar(d.resumen, getString(R.string.bloqueo_resumen,
                    getResources().getQuantityString(R.plurals.semanas, semanas, semanas),
                    Textos.dia(hoy.plusWeeks(semanas).toString()),
                    Textos.monedas(this, Finanzas.premioBloqueo(h.saldo, pbSemanal, semanas))));
        };
        d.semanas.setValue(inicial);
        d.semanas.addOnChangeListener((s, v, deUsuario) -> resumen.run());
        resumen.run();
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.bloquear_titulo, h.nombre))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.bloquear_hucha,
                        (x, w) -> modelo.bloquear(h, hoy.plusWeeks((int) d.semanas.getValue()).toString()))
                .show();
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_hu_interes, R.id.interes),
                new Guia.Paso(R.string.guia_hu_nueva, R.id.nueva),
                new Guia.Paso(R.string.guia_hu_huchas, R.id.huchas, R.id.sin_huchas)};
    }
}
