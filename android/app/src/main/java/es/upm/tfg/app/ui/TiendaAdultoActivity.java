package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.databinding.ActivityTiendaAdultoBinding;
import es.upm.tfg.app.databinding.DialogoInflacionBinding;
import es.upm.tfg.app.databinding.DialogoCantidadBinding;
import es.upm.tfg.app.databinding.DialogoInteresBinding;
import es.upm.tfg.app.databinding.DialogoRecompensaBinding;
import es.upm.tfg.app.databinding.ItemReglaBinding;

/**
 * Tienda y ahorro para el adulto (propuesta B): arriba, entregar o cancelar compras y marcar lo que
 * ha pagado en mano (solo si hay algo); luego los premios a la venta en cuadrícula (al tocar uno, se
 * edita o se retira) y las reglas del dinero de la familia: interés de las huchas, premio por
 * bloquearlas, espera de la lista de deseos e inflación.
 */
public class TiendaAdultoActivity extends Pantalla {

    /** El máximo del servidor: 2000 = 20 % al mes. */
    private static final int MAXIMA_INFLACION_PB = 2000;

    private ActivityTiendaAdultoBinding vista;
    private TiendaAdultoViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTiendaAdultoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);

        modelo = new ViewModelProvider(this).get(TiendaAdultoViewModel.class);
        AdaptadorTarjetas porEntregar = new AdaptadorTarjetas();
        AdaptadorTarjetas pagos = new AdaptadorTarjetas();
        AdaptadorPremios recompensas = new AdaptadorPremios(r -> opcionesPremio(modelo.estado().getValue(), r));
        vista.porEntregar.setLayoutManager(new LinearLayoutManager(this));
        vista.porEntregar.setAdapter(porEntregar);
        vista.pagos.setLayoutManager(new LinearLayoutManager(this));
        vista.pagos.setAdapter(pagos);
        vista.recompensas.setLayoutManager(new GridLayoutManager(this, 2));
        vista.recompensas.setAdapter(recompensas);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.nueva.setOnClickListener(v -> elegirPlantilla(modelo.estado().getValue()));
        regla(vista.reglaInteres, R.drawable.ic_nav_huchas, R.color.area_pg, R.color.area_pg_claro, R.string.interes_huchas,
                v -> pedirInteres(modelo.estado().getValue().interes));
        regla(vista.reglaBloqueo, R.drawable.ic_candado, R.color.primario, R.color.primario_claro,
                R.string.bloqueo_adulto_titulo, v -> pedirBloqueo(modelo.estado().getValue().bloqueoPbSemanal));
        regla(vista.reglaDeseos, R.drawable.ic_reloj, R.color.area_rr, R.color.acento_claro, R.string.deseos_adulto_titulo,
                v -> pedirEsperaDeseos(modelo.estado().getValue().diasEsperaDeseos));
        regla(vista.reglaLogros, R.drawable.ic_logros, R.color.area_dt, R.color.area_dt_claro, R.string.logros_adulto_titulo,
                v -> pedirBellotasPorLogro(modelo.estado().getValue().bellotasPorLogro));
        regla(vista.reglaInflacion, R.drawable.ic_grafica, R.color.area_pf, R.color.area_pf_claro, R.string.inflacion_tienda,
                v -> pedirInflacion(modelo.estado().getValue().inflacion));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            Animar.revelar(vista.contenido, e.cargado || e.error != null);
            boolean interes = e.interes != null && Boolean.TRUE.equals(e.interes.activa);
            valorRegla(vista.reglaInteres, interes ? getString(R.string.regla_interes, Finanzas.tipo(e.interes.tipoPb),
                    getString("MENSUAL".equals(e.interes.periodicidad) ? R.string.regla_mes : R.string.regla_semana))
                    : getString(R.string.regla_desactivada), textoInteres(e.interes));
            valorRegla(vista.reglaBloqueo, e.bloqueoPbSemanal > 0 ? "+" + getString(R.string.regla_interes,
                    Finanzas.tipo(e.bloqueoPbSemanal), getString(R.string.regla_semana)) : getString(R.string.regla_desactivada),
                    e.bloqueoPbSemanal > 0 ? getString(R.string.bloqueo_adulto_resumen, Finanzas.tipo(e.bloqueoPbSemanal),
                            Finanzas.premioBloqueo(100, e.bloqueoPbSemanal, 4)) : getString(R.string.bloqueo_adulto_sin_premio));
            String dias = getResources().getQuantityString(R.plurals.dias, e.diasEsperaDeseos, e.diasEsperaDeseos);
            valorRegla(vista.reglaDeseos, dias, getString(R.string.deseos_adulto_resumen, dias));
            valorRegla(vista.reglaLogros, e.bellotasPorLogro > 0 ? getString(R.string.recompensa, e.bellotasPorLogro) : getString(R.string.regla_desactivada),
                    e.bellotasPorLogro > 0 ? getResources().getQuantityString(R.plurals.logros_adulto_resumen,
                            e.bellotasPorLogro, e.bellotasPorLogro) : getString(R.string.logros_adulto_sin_premio));
            if (e.bellotasPorLogro > 0) {
                LogoBellota.alLado(vista.reglaLogros.valor, true);
            }
            boolean inflacion = e.inflacion != null && Boolean.TRUE.equals(e.inflacion.activa);
            valorRegla(vista.reglaInflacion, inflacion ? getString(R.string.regla_interes, Finanzas.tipo(e.inflacion.tipoMensualPb),
                    getString(R.string.regla_mes)) : getString(R.string.regla_desactivada), textoInflacion(e.inflacion));
            porEntregar.submitList(tarjetasCompras(e));
            pagos.submitList(tarjetasPagos(e));
            recompensas.submitList(e.recompensas);
            boolean listo = e.cargado && e.error == null;
            vista.tituloPorEntregar.setVisibility(e.porEntregar.isEmpty() ? View.GONE : View.VISIBLE);
            vista.tituloDebes.setVisibility(e.pagos.isEmpty() ? View.GONE : View.VISIBLE);
            vista.sinRecompensas.setVisibility(listo && e.recompensas.isEmpty() ? View.VISIBLE : View.GONE);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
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
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);
        modelo.cargar();
    }

    private String textoInteres(Dto.ReglaInteres r) {
        if (r == null || !Boolean.TRUE.equals(r.activa)) {
            return getString(R.string.interes_desactivado);
        }
        return getString(R.string.interes_resumen, Finanzas.tipo(r.tipoPb),
                getString("MENSUAL".equals(r.periodicidad) ? R.string.cada_mes : R.string.cada_semana).toLowerCase(Locale.ROOT),
                getString("COMPUESTO".equals(r.modalidad) ? R.string.interes_compuesto : R.string.interes_simple).toLowerCase(Locale.ROOT),
                r.proximaLiquidacion == null ? "—" : Textos.dia(r.proximaLiquidacion));
    }

    private String textoInflacion(Dto.ReglaInflacion r) {
        if (r == null || !Boolean.TRUE.equals(r.activa)) {
            return getString(R.string.inflacion_desactivada);
        }
        return getString(R.string.inflacion_resumen, Finanzas.tipo(r.tipoMensualPb),
                r.proximaSubida == null ? "—" : Textos.dia(r.proximaSubida));
    }

    private List<Tarjeta> tarjetasCompras(TiendaAdultoViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Compra c : e.porEntregar) {
            lista.add(Tarjeta.de("c" + c.id, c.nombreRecompensa)
                    .cifra(Textos.monedas(this, c.precioPagado))
                    .detalle(getString(R.string.pedida_por, e.nombre(c.hijoId)))
                    .secundaria(getString(R.string.cancelar_compra), () -> Dialogos.confirmar(this,
                            getString(R.string.cancelar_compra_titulo, c.nombreRecompensa),
                            getString(R.string.cancelar_compra_mensaje, e.nombre(c.hijoId), Textos.monedas(this, c.precioPagado)),
                            getString(R.string.cancelar_compra), () -> modelo.cancelar(c)))
                    .principal(getString(R.string.entregar), () -> modelo.entregar(c), true)
                    .crear());
        }
        return lista;
    }

    private List<Tarjeta> tarjetasPagos(TiendaAdultoViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.PagoPendiente p : e.pagos) {
            lista.add(Tarjeta.de("p" + p.id, getString(R.string.debes_a, e.nombre(p.hijoId)))
                    .cifra(Finanzas.euros(p.importeCentimos))
                    .detalle(getString("COMPRA".equals(p.origen) ? R.string.origen_compra : R.string.origen_canje))
                    .principal(getString(R.string.ya_pagado), () -> modelo.marcarPagado(p), true)
                    .crear());
        }
        return lista;
    }

    /** Pinta una tarjeta de regla: su icono con sus colores y su nombre; al tocarla, {@code alTocar}. */
    private void regla(ItemReglaBinding r, int icono, int color, int fondo, int nombre, View.OnClickListener alTocar) {
        r.icono.setImageResource(icono);
        r.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, color)));
        r.icono.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fondo)));
        r.nombre.setText(nombre);
        r.getRoot().setOnClickListener(alTocar);
    }

    /** El valor en corto en la tarjeta; el lector de pantalla lee la explicación larga. */
    private void valorRegla(ItemReglaBinding r, String valor, String explicacion) {
        r.valor.setText(valor);
        r.getRoot().setContentDescription(getString(R.string.regla_descripcion, r.nombre.getText(), explicacion));
    }

    /** Al tocar un premio: editarlo o retirarlo de la tienda. */
    private void opcionesPremio(TiendaAdultoViewModel.Estado e, Dto.Recompensa r) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(r.nombre)
                .setItems(new String[] {getString(R.string.editar), getString(R.string.retirar)}, (d, i) -> {
                    if (i == 0) {
                        pedirRecompensa(e, null, r);
                    } else {
                        Dialogos.confirmar(this, getString(R.string.retirar_titulo, r.nombre),
                                getString(R.string.retirar_mensaje), getString(R.string.retirar), () -> modelo.archivar(r));
                    }
                })
                .show();
    }

    /** El precio de una plantilla en bellotas; las de euros, con el cambio de esta familia. */
    private static long precioSugerido(TiendaAdultoViewModel.Estado e, Dto.PlantillaRecompensa p) {
        return p.precioEuros != null ? Math.round(p.precioEuros * e.monedasPorEuro) : p.precioSugerido;
    }

    /** «Nuevo premio»: la hoja con «Crea el tuyo» y los premios ya hechos, por tipo. */
    private void elegirPlantilla(TiendaAdultoViewModel.Estado e) {
        List<HojaNueva.Opcion> opciones = new ArrayList<>();
        for (Dto.PlantillaRecompensa p : e.plantillas) {
            String grupo = getString("DINERO_REAL".equals(p.tipo) ? R.string.grupo_dinero
                    : "ACTIVIDAD".equals(p.tipo) ? R.string.grupo_planes : R.string.grupo_regalos);
            opciones.add(new HojaNueva.Opcion(grupo, p.nombre, Textos.monedas(this, precioSugerido(e, p)),
                    Iconos.dibujo(p.icono, p.tipo), 0, 0, () -> pedirRecompensa(e, p, null),
                    () -> HojaNueva.editarPlantilla(this, p.nombre, precioSugerido(e, p), p.precioEuros, p.propia,
                            c -> modelo.editarPlantilla(p.id, c), () -> modelo.quitarPlantilla(p.id))));
        }
        HojaNueva.mostrar(this, R.string.nuevo_premio, R.string.nuevo_premio_propio, HojaNueva.agrupadas(opciones),
                () -> pedirRecompensa(e, null, null));
    }

    /**
     * Alta de una recompensa (en blanco o desde una plantilla) o edición de una que ya está a la venta
     * ({@code existente}). Al editar solo se envían los campos que cambian; un cambio de precio queda
     * en el historial del servidor y no afecta a las compras ya hechas.
     */
    private void pedirRecompensa(TiendaAdultoViewModel.Estado e, Dto.PlantillaRecompensa plantilla,
            Dto.Recompensa existente) {
        DialogoRecompensaBinding d = DialogoRecompensaBinding.inflate(getLayoutInflater());
        CampoEuros.poner(d.campoPrecio);
        CampoEuros.poner(d.campoPackPrecio);
        for (Dto.Categoria c : e.categorias) {
            Chips.opcion(d.categoria, c.nombre, c.id, Iconos.categoria(c.icono));
        }
        if (!e.categorias.isEmpty()) {
            Chips.marcar(d.categoria, e.categorias.get(0).id);
        }
        String inicial = existente != null ? existente.icono : plantilla != null ? plantilla.icono : "regalo";
        SelectorIcono iconos = new SelectorIcono(d.iconos, inicial);
        // Lo que casi nunca hace falta, plegado; abierto si el premio ya lo usa.
        boolean conAvanzadas = existente != null && (existente.existencias != null || existente.tienePack()
                || existente.suscripcion);
        Runnable plegar = () -> {
            boolean abiertas = d.avanzadas.getVisibility() == View.VISIBLE;
            d.verAvanzadas.setIconResource(abiertas ? R.drawable.ic_flecha_arriba : R.drawable.ic_flecha_abajo);
        };
        d.avanzadas.setVisibility(conAvanzadas ? View.VISIBLE : View.GONE);
        plegar.run();
        d.verAvanzadas.setOnClickListener(v -> {
            d.avanzadas.setVisibility(d.avanzadas.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            plegar.run();
        });
        if (plantilla != null) {
            // Desde una plantilla, solo el nombre y el precio: el tipo, la categoría y el dibujo ya vienen.
            d.basicos.setVisibility(View.GONE);
            d.cabecera.setVisibility(View.VISIBLE);
            d.cabeceraIcono.setImageResource(Iconos.dibujo(plantilla.icono, plantilla.tipo));
            d.cabeceraTexto.setText(getString(R.string.plantilla_cabecera, getString(
                    "DINERO_REAL".equals(plantilla.tipo) ? R.string.tipo_dinero
                            : "ACTIVIDAD".equals(plantilla.tipo) ? R.string.tipo_actividad : R.string.tipo_regalo)));
        }
        d.guardarPlantilla.setVisibility(existente == null && plantilla == null ? View.VISIBLE : View.GONE);
        if (existente == null && plantilla == null) {
            // Mientras no elija otro, el icono sigue al tipo (dinero real → moneda, actividad → excursión).
            d.tipo.setOnCheckedChangeListener((g, id) -> iconos.elegir(Iconos.porTipo(
                    id == R.id.tipo_dinero ? "DINERO_REAL" : id == R.id.tipo_actividad ? "ACTIVIDAD" : "REGALO")));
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
                long c = Finanzas.centimos(Dialogos.numero(s), e.monedasPorEuro);
                d.campoPrecio.setHelperText(c > 0 ? getString(R.string.equivale_a, Finanzas.euros(c)) : null);
            }
        });
        if (plantilla != null) {
            d.nombre.setText(plantilla.nombre);
            // Las de dinero real traen su importe en euros: en monedas depende del cambio de la familia.
            long precio = precioSugerido(e, plantilla);
            d.precio.setText(String.valueOf(precio));
            d.tipo.check("DINERO_REAL".equals(plantilla.tipo) ? R.id.tipo_dinero
                    : "ACTIVIDAD".equals(plantilla.tipo) ? R.id.tipo_actividad : R.id.tipo_regalo);
            Chips.marcar(d.categoria, plantilla.categoriaId);
        }
        if (existente != null) {
            d.nombre.setText(existente.nombre);
            d.precio.setText(String.valueOf(existente.precio));
            d.suscripcion.setChecked(existente.suscripcion);
            if (existente.existencias != null) {
                d.existencias.setText(String.valueOf(existente.existencias));
            }
            if (existente.tienePack()) {
                d.packUnidades.setText(String.valueOf(existente.packUnidades));
                d.packPrecio.setText(String.valueOf(existente.packPrecio));
            }
            d.tipo.check("DINERO_REAL".equals(existente.tipo) ? R.id.tipo_dinero
                    : "ACTIVIDAD".equals(existente.tipo) ? R.id.tipo_actividad : R.id.tipo_regalo);
            if (existente.categoria != null) {
                Chips.marcar(d.categoria, existente.categoria.id);
            }
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.nueva_recompensa : R.string.editar_recompensa)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(existente == null ? R.string.publicar : R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            long precio = Dialogos.numero(d.precio.getText());
            Long categoria = Chips.elegido(d.categoria);
            int marcado = d.tipo.getCheckedRadioButtonId();
            String tipo = marcado == R.id.tipo_dinero ? "DINERO_REAL"
                    : marcado == R.id.tipo_actividad ? "ACTIVIDAD" : "REGALO";
            boolean eurosExactos = !"DINERO_REAL".equals(tipo) || Finanzas.centimos(precio, e.monedasPorEuro) >= 0;
            d.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
            d.campoPrecio.setError(precio <= 0 ? getString(R.string.falta_cantidad)
                    : eurosExactos ? null : getString(R.string.no_exacto));
            if (nombre.isEmpty() || precio <= 0 || !eurosExactos || categoria == null) {
                return false;
            }
            String textoExistencias = AccesoAdultoActivity.texto(d.existencias.getText());
            Integer existencias = textoExistencias.isEmpty() ? null : (int) Dialogos.numero(textoExistencias);
            long packUnidades = Dialogos.numero(d.packUnidades.getText());
            long packPrecio = Dialogos.numero(d.packPrecio.getText());
            boolean hayPack = packUnidades > 0 || packPrecio > 0;
            String errorPack = !hayPack ? null : packUnidades < 2 || packUnidades > 100 ? getString(R.string.pack_unidades_error)
                    : packPrecio <= 0 ? getString(R.string.falta_cantidad)
                    : d.suscripcion.isChecked() ? getString(R.string.pack_sin_suscripcion) : null;
            d.campoPackUnidades.setError(errorPack);
            if (errorPack != null) {
                d.avanzadas.setVisibility(View.VISIBLE);
                plegar.run();
                return false;
            }
            if (existente != null) {
                Dto.CambiosRecompensa cambios = new Dto.CambiosRecompensa();
                cambios.nombre = nombre.equals(existente.nombre) ? null : nombre;
                cambios.tipo = tipo.equals(existente.tipo) ? null : tipo;
                cambios.categoriaId = existente.categoria != null && existente.categoria.id == categoria
                        ? null : categoria;
                cambios.precio = precio == existente.precio ? null : precio;
                cambios.icono = iconos.codigo().equals(existente.icono) ? null : iconos.codigo();
                cambios.suscripcion = d.suscripcion.isChecked() == existente.suscripcion ? null : d.suscripcion.isChecked();
                cambios.existencias = existencias == null || existencias.equals(existente.existencias) ? null : existencias;
                if (hayPack && (!existente.tienePack() || existente.packUnidades != packUnidades
                        || existente.packPrecio != packPrecio)) {
                    cambios.packUnidades = (int) packUnidades;
                    cambios.packPrecio = packPrecio;
                }
                modelo.editarRecompensa(existente, cambios);
                return true;
            }
            modelo.crearRecompensa(new Dto.NuevaRecompensa(nombre, tipo, categoria, precio,
                    plantilla == null ? null : plantilla.id, iconos.codigo(), d.suscripcion.isChecked(),
                    existencias, hayPack ? (int) packUnidades : null, hayPack ? packPrecio : null));
            if (d.guardarPlantilla.getVisibility() == View.VISIBLE && d.guardarPlantilla.isChecked()) {
                Dto.NuevaPlantillaRecompensa p = new Dto.NuevaPlantillaRecompensa();
                p.nombre = nombre;
                p.tipo = tipo;
                p.categoriaId = categoria;
                p.icono = iconos.codigo();
                if ("DINERO_REAL".equals(tipo)) {
                    p.precioEuros = Finanzas.centimos(precio, e.monedasPorEuro) / 100.0;
                } else {
                    p.precioSugerido = precio;
                }
                modelo.crearPlantilla(p);
            }
            return true;
        });
    }

    /** Porcentaje mensual, con un ejemplo en vivo de lo que costaría un premio de 100 dentro de un año. */
    private void pedirInflacion(Dto.ReglaInflacion actual) {
        DialogoInflacionBinding d = DialogoInflacionBinding.inflate(getLayoutInflater());
        if (actual != null) {
            d.tipo.setText(Finanzas.tipo(actual.tipoMensualPb).replace(Finanzas.PORCENTAJE, ""));
            d.activa.setChecked(Boolean.TRUE.equals(actual.activa));
        } else {
            d.tipo.setText("1");
        }
        Runnable ejemplo = () -> {
            int pb = Finanzas.puntosBasicos(AccesoAdultoActivity.texto(d.tipo.getText()));
            d.ejemplo.setText(pb <= 0 || pb > MAXIMA_INFLACION_PB ? getString(R.string.inflacion_tipo_invalido)
                    : getString(R.string.inflacion_ejemplo, Finanzas.precioTrasInflacion(100, pb, 12)));
        };
        ejemplo.run();
        d.tipo.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                ejemplo.run();
            }
        });
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.inflacion_tienda)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            int pb = Finanzas.puntosBasicos(AccesoAdultoActivity.texto(d.tipo.getText()));
            boolean valido = pb > 0 && pb <= MAXIMA_INFLACION_PB;
            d.campoTipo.setError(valido ? null : getString(R.string.inflacion_tipo_invalido));
            if (!valido) {
                return false;
            }
            modelo.configurarInflacion(new Dto.ReglaInflacion(pb, d.activa.isChecked()));
            return true;
        });
    }

    /** Tipo, periodicidad y modalidad, con un ejemplo en vivo de lo que ganaría una hucha de 100. */
    /** Premio semanal de las huchas bloqueadas, en % (0 = sin premio). Solo cuenta para los bloqueos nuevos. */
    private void pedirBloqueo(int actual) {
        DialogoCantidadBinding d = DialogoCantidadBinding.inflate(getLayoutInflater());
        Ayuda.marcar(d.explicacion, R.string.bloqueo_adulto_explicacion);
        d.campo.setHint(R.string.bloqueo_adulto_tipo);
        d.cantidad.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        d.cantidad.setText(Finanzas.tipo(actual).replace(Finanzas.PORCENTAJE, "").replace("%", "").trim());
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.bloqueo_adulto_titulo)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String texto = AccesoAdultoActivity.texto(d.cantidad.getText());
            int pb = texto.isEmpty() ? -1 : texto.matches("0+([.,]0*)?") ? 0 : Finanzas.puntosBasicos(texto);
            boolean valido = pb >= 0 && pb <= 1000;
            d.campo.setError(valido ? null : getString(R.string.bloqueo_adulto_invalido));
            if (valido) {
                modelo.configurarBloqueo(pb);
            }
            return valido;
        });
    }

    /** De 1 a 7 días: lo bastante para que se pase un capricho y no tanto que aburra. */
    private void pedirEsperaDeseos(int actual) {
        String[] opciones = new String[7];
        for (int i = 0; i < 7; i++) {
            opciones[i] = getResources().getQuantityString(R.plurals.dias, i + 1, i + 1);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.deseos_adulto_titulo)
                .setSingleChoiceItems(opciones, Math.max(0, Math.min(6, actual - 1)), (d, i) -> {
                    d.dismiss();
                    if (i + 1 != actual) {
                        modelo.configurarEsperaDeseos(i + 1);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /**
     * Premio en bellotas por cada logro de un hijo, pagado del banco de la familia como una tarea: así
     * el logro no crea bellotas de la nada. Cantidades pequeñas: el logro ya da experiencia.
     */
    private void pedirBellotasPorLogro(int actual) {
        int[] valores = {0, 2, 5, 10, 20};
        String[] opciones = new String[valores.length];
        int elegido = 0;
        for (int i = 0; i < valores.length; i++) {
            opciones[i] = valores[i] == 0 ? getString(R.string.logros_adulto_nada)
                    : getResources().getQuantityString(R.plurals.bellotas_n, valores[i], valores[i]);
            if (valores[i] == actual) {
                elegido = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logros_adulto_titulo)
                .setSingleChoiceItems(opciones, elegido, (d, i) -> {
                    d.dismiss();
                    if (valores[i] != actual) {
                        modelo.configurarBellotasPorLogro(valores[i]);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    private void pedirInteres(Dto.ReglaInteres actual) {
        DialogoInteresBinding d = DialogoInteresBinding.inflate(getLayoutInflater());
        if (actual != null) {
            d.tipo.setText(Finanzas.tipo(actual.tipoPb).replace(Finanzas.PORCENTAJE, ""));
            d.periodicidad.check("MENSUAL".equals(actual.periodicidad) ? R.id.mensual : R.id.semanal);
            d.modalidad.check("COMPUESTO".equals(actual.modalidad) ? R.id.compuesto : R.id.simple);
            d.activa.setChecked(Boolean.TRUE.equals(actual.activa));
        } else {
            d.tipo.setText("2");
        }
        Runnable ejemplo = () -> {
            int pb = Finanzas.puntosBasicos(AccesoAdultoActivity.texto(d.tipo.getText()));
            if (pb < 0) {
                d.ejemplo.setText(R.string.interes_tipo_invalido);
                return;
            }
            boolean mensual = d.periodicidad.getCheckedRadioButtonId() == R.id.mensual;
            boolean compuesto = d.modalidad.getCheckedRadioButtonId() == R.id.compuesto;
            d.ejemplo.setText(getString(R.string.interes_ejemplo,
                    Finanzas.interes(100, pb),
                    getResources().getQuantityString(mensual ? R.plurals.meses : R.plurals.semanas, 10, 10),
                    Finanzas.saldoTras(100, 0, pb, compuesto, 10)));
        };
        ejemplo.run();
        d.tipo.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int c, int x) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                ejemplo.run();
            }
        });
        d.periodicidad.setOnCheckedChangeListener((g, id) -> ejemplo.run());
        d.modalidad.setOnCheckedChangeListener((g, id) -> ejemplo.run());
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.interes_huchas)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            int pb = Finanzas.puntosBasicos(AccesoAdultoActivity.texto(d.tipo.getText()));
            d.campoTipo.setError(pb > 0 ? null : getString(R.string.interes_tipo_invalido));
            if (pb <= 0) {
                return false;
            }
            modelo.configurarInteres(new Dto.ReglaInteres(pb,
                    d.modalidad.getCheckedRadioButtonId() == R.id.compuesto ? "COMPUESTO" : "SIMPLE",
                    d.periodicidad.getCheckedRadioButtonId() == R.id.mensual ? "MENSUAL" : "SEMANAL",
                    d.activa.isChecked()));
            return true;
        });
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_tt_entregar, R.id.por_entregar, R.id.titulo_por_entregar),
                new Guia.Paso(R.string.guia_tt_pagos, R.id.pagos, R.id.titulo_debes),
                new Guia.Paso(R.string.guia_tt_nueva, R.id.nueva),
                new Guia.Paso(R.string.guia_tt_recompensas, R.id.recompensas, R.id.sin_recompensas),
                new Guia.Paso(R.string.guia_tt_interes, R.id.regla_interes),
                new Guia.Paso(R.string.guia_tt_bloqueo, R.id.regla_bloqueo),
                new Guia.Paso(R.string.guia_tt_inflacion, R.id.regla_inflacion)};
    }
}
