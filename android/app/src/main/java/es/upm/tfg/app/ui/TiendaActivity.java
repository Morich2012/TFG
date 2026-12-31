package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.CosteCompra;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Finanzas;
import es.upm.tfg.app.datos.Packs;
import es.upm.tfg.app.datos.Precios;
import es.upm.tfg.app.datos.Presupuestos;
import es.upm.tfg.app.datos.Ritmos;
import es.upm.tfg.app.datos.Suscripciones;
import es.upm.tfg.app.databinding.ActivityTiendaBinding;

/**
 * Tienda del hijo. Cada recompensa enseña lo que cuesta, cuánto le quedaría o le faltaría y qué
 * parte de su hucha más cercana a la meta supone (coste de oportunidad). Antes de comprar se le
 * pregunta si lo necesita o solo le apetece, y después se le muestra el mensaje del servidor.
 */
public class TiendaActivity extends Pantalla {

    private ActivityTiendaBinding vista;
    private TiendaViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityTiendaBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);

        modelo = new ViewModelProvider(this).get(TiendaViewModel.class);
        AdaptadorTarjetas recompensas = new AdaptadorTarjetas();
        AdaptadorTarjetas compras = new AdaptadorTarjetas();
        vista.recompensas.setLayoutManager(new LinearLayoutManager(this));
        vista.recompensas.setAdapter(recompensas);
        vista.compras.setLayoutManager(new LinearLayoutManager(this));
        vista.compras.setAdapter(compras);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.monedero.canjear.setVisibility(View.VISIBLE);
        vista.monedero.canjear.setOnClickListener(v -> pedirCanje(modelo.estado().getValue()));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            // La primera vez, hasta que llegan los datos, no se enseña «0 bellotas»; luego sale todo junto.
            Animar.revelar((View) vista.monedero.getRoot().getParent(), modelo.conDatos() || e.error != null);
            Monedero.pintar(vista.monedero, e.saldo, e.monedasPorEuro,
                    !e.cargando && e.error == null ? modelo.familiaId + "-" + modelo.miembroId : null);
            recompensas.submitList(tarjetasRecompensas(e));
            compras.submitList(tarjetasCompras(e));
            boolean listo = !e.cargando && e.error == null;
            vista.sinRecompensas.setVisibility(listo && e.recompensas.isEmpty() ? View.VISIBLE : View.GONE);
            vista.sinCompras.setVisibility(listo && e.compras.isEmpty() ? View.VISIBLE : View.GONE);
            boolean inflacion = e.inflacion != null && Boolean.TRUE.equals(e.inflacion.activa);
            vista.inflacion.setVisibility(inflacion ? View.VISIBLE : View.GONE);
            if (inflacion) {
                vista.inflacion.setText(getString(R.string.inflacion_hijo, Finanzas.tipo(e.inflacion.tipoMensualPb),
                        Finanzas.precioTrasInflacion(100, e.inflacion.tipoMensualPb, 12),
                        e.inflacion.proximaSubida == null ? "—" : Textos.dia(e.inflacion.proximaSubida)));
            }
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
                Dialogos.informar(this, getString(R.string.piensa), texto);
            }
        });
        modelo.suscrito().observe(this, x -> {
            Dto.Suscripcion s = x.tomar();
            if (s != null) {
                avisoSuscrito(s);
            }
        });
        modelo.resultadoComparacion().observe(this, m -> {
            String texto = m.tomar();
            if (texto != null) {
                Dialogos.informar(this, getString(R.string.comparacion_titulo), texto);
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
        BarraHijo.poner(this, findViewById(R.id.barra_inferior), R.id.nav_tienda);
        modelo.cargar();
    }

    /**
     * Cada recompensa con su dibujo, lo que le quedaría o la barra de lo que le falta, y su precio en
     * la tarea que más hace. Si no le llega, «Ahorrar para esto» crea una hucha con ella como meta.
     */
    private List<Tarjeta> tarjetasRecompensas(TiendaViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        if (e.comparacion != null) {
            lista.add(tarjetaComparacion(e.comparacion));
        }
        // Cada premio con una tarea distinta, y otro reparto cada día.
        List<Long> ids = new ArrayList<>();
        for (Dto.Recompensa r : e.recompensas) {
            ids.add(r.id);
        }
        Map<Long, CosteCompra.Tarea> tareaDe = CosteCompra.tareaDeCadaPremio(ids, e.tareas,
                LocalDate.now().toEpochDay());
        for (Dto.Recompensa r : e.recompensas) {
            if (r.suscripcion) {
                lista.add(tarjetaSuscripcion(r, e));
                continue;
            }
            boolean agotada = r.existencias != null && r.existencias == 0;
            boolean llega = e.saldo >= r.precio;
            StringBuilder detalle = new StringBuilder(llega
                    ? Textos.quedarian(this, e.saldo - r.precio)
                    : getString(R.string.te_faltan, Textos.faltan(this, r.precio - e.saldo)));
            CosteCompra.Tarea tarea = tareaDe.containsKey(r.id) ? tareaDe.get(r.id) : e.tarea;
            long veces = tarea == null ? -1 : CosteCompra.veces(r.precio, tarea.paga);
            if (veces > 0) {
                detalle.append('\n').append(getString(R.string.precio_en_tareas,
                        getResources().getQuantityString(R.plurals.veces, (int) veces, (int) veces), tarea.titulo));
            }
            if (r.escasez) {
                // Oferta y demanda: quedan pocas y por eso cuesta más.
                detalle.append('\n').append(getString(R.string.escasez_hijo, r.existencias,
                        Textos.monedas(this, r.precioBase)));
            } else if (r.existencias != null) {
                detalle.append('\n').append(agotada ? getString(R.string.agotada) : getResources().getQuantityString(R.plurals.quedan_tienda, r.existencias, r.existencias));
            }
            // El pack solo se enseña si quedan unidades para él (con 2 helados no hay pack de 3).
            if (r.tienePack() && (r.existencias == null || r.existencias >= r.packUnidades)) {
                long ahorro = Packs.ahorro(r.precio, r.packUnidades, r.packPrecio);
                detalle.append('\n').append(getString(ahorro > 0 ? R.string.pack_ahorra : ahorro < 0 ? R.string.pack_mas_caro
                                : R.string.pack_igual, String.valueOf(r.packUnidades), Textos.monedas(this, r.packPrecio),
                        Packs.unitario(r.packPrecio, r.packUnidades), Textos.monedas(this, Math.abs(ahorro))));
            }
            Dto.Deseo deseo = e.deseos.get(r.id);
            if (deseo != null) {
                detalle.append('\n').append(deseo.disponible ? getString(R.string.deseo_listo)
                        : getString(R.string.deseo_esperando, Textos.fechaHora(deseo.disponibleEn)));
            }
            Tarjeta.Builder t = Tarjeta.de("r" + r.id, r.nombre)
                    .icono(Iconos.dibujo(r.icono, r.tipo))
                    .cifra(Textos.monedas(this, r.precio))
                    .detalle(detalle.toString())
                    .progreso(llega ? null : (int) (Math.max(0, e.saldo) * 100 / r.precio))
                    .principal(getString(R.string.comprar), () -> elegirUnidadOPack(r, e),
                            llega && !agotada && (deseo == null || deseo.disponible));
            if (deseo != null) {
                // En la lista: pasada la espera, la pregunta es si aún lo quiere.
                t.secundaria(getString(deseo.disponible ? R.string.ya_no_lo_quiero : R.string.quitar_de_la_lista),
                        () -> modelo.descartarDeseo(deseo));
            } else if (llega && !agotada && e.puedeDesear) {
                // Justo cuando podría comprarlo por impulso, la opción de esperar.
                t.secundaria(getString(R.string.pensarmelo), () -> modelo.apuntarDeseo(r));
            } else if (!llega && !agotada && BarraHijo.puedeCrearHuchas() && !yaAhorraPara(r, e)) {
                t.secundaria(getString(R.string.ahorrar_para_esto), () -> modelo.ahorrarPara(r, id -> {
                    Toast.makeText(this, getString(R.string.hucha_creada_para, r.nombre), Toast.LENGTH_SHORT).show();
                    HuchasActivity.mostrarAlLlegar(id);
                    BarraHijo.abrir(this, R.id.nav_huchas);
                }));
            }
            lista.add(t.crear());
        }
        return lista;
    }

    /** La comparación del día: sin responder, las dos ofertas; respondida, el resultado. */
    private Tarjeta tarjetaComparacion(Dto.Comparacion c) {
        String ofertas = getString(R.string.comparacion_ofertas, String.valueOf(c.a.unidades), c.producto, Textos.monedas(this, c.a.precio),
                String.valueOf(c.b.unidades), Textos.monedas(this, c.b.precio));
        Tarjeta.Builder t = Tarjeta.de("comparacion", getString(R.string.comparacion_titulo)).icono(R.drawable.ic_comparar);
        if (c.respuesta == null) {
            return t.detalle(ofertas).principal(getString(R.string.responder), () -> responder(c), true).crear();
        }
        return t.detalle(ofertas + "\n" + getString(Boolean.TRUE.equals(c.acertada) ? R.string.comparacion_hecha_bien
                : R.string.comparacion_hecha_mal, c.correcta)).crear();
    }

    private void responder(Dto.Comparacion c) {
        String[] opciones = {
            getString(R.string.comparacion_opcion, "A", String.valueOf(c.a.unidades), c.producto, Textos.monedas(this, c.a.precio)),
            getString(R.string.comparacion_opcion, "B", String.valueOf(c.b.unidades), c.producto, Textos.monedas(this, c.b.precio))
        };
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.comparacion_pregunta)
                .setItems(opciones, (d, i) -> modelo.responderComparacion(c, i == 0 ? "A" : "B"))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /** Si la recompensa tiene pack y le llega, elige entre una unidad o el pack (con su precio por unidad). */
    private void elegirUnidadOPack(Dto.Recompensa r, TiendaViewModel.Estado e) {
        boolean packPosible = r.tienePack() && e.saldo >= r.packPrecio
                && (r.existencias == null || r.existencias >= r.packUnidades);
        if (!packPosible) {
            confirmarCompra(r, e, false);
            return;
        }
        String[] opciones = {
            getString(R.string.comprar_una, Textos.monedas(this, r.precio)),
            getString(R.string.comprar_pack, String.valueOf(r.packUnidades), Textos.monedas(this, r.packPrecio),
                    Packs.unitario(r.packPrecio, r.packUnidades))
        };
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.comprar_cuantas, r.nombre))
                .setItems(opciones, (d, i) -> confirmarCompra(r, e, i == 1))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /**
     * Una recompensa semanal: lo que suma al mes y al año, y suscribirse, darse de baja o
     * reactivarla si se pausó por falta de saldo.
     */
    private Tarjeta tarjetaSuscripcion(Dto.Recompensa r, TiendaViewModel.Estado e) {
        Dto.Suscripcion s = e.suscripciones.get(r.id);
        StringBuilder detalle = new StringBuilder(getString(R.string.suscripcion_suma,
                Textos.monedas(this, Suscripciones.alMes(r.precio)), Textos.monedas(this, Suscripciones.alAnio(r.precio))));
        Tarjeta.Builder t = Tarjeta.de("r" + r.id, r.nombre)
                .icono(Iconos.dibujo(r.icono, r.tipo))
                .cifra(getString(R.string.precio_semanal, Textos.monedas(this, r.precio)));
        if (s == null) {
            boolean llega = e.saldo >= r.precio;
            if (!e.puedeSuscribir) {
                detalle.append('\n').append(getString(R.string.suscripcion_bloqueada));
            } else if (!llega) {
                detalle.append('\n').append(getString(R.string.te_faltan, Textos.faltan(this, r.precio - e.saldo)));
            }
            t.principal(getString(R.string.suscribirme), () -> confirmarSuscripcion(r, e), e.puedeSuscribir && llega);
        } else if ("PAUSADA".equals(s.estado)) {
            detalle.append('\n').append(getString(R.string.suscripcion_pausada));
            t.principal(getString(R.string.reactivar), () -> modelo.cambiarSuscripcion(s, false), e.saldo >= r.precio)
                    .secundaria(getString(R.string.darme_de_baja), () -> confirmarBaja(s, r));
        } else {
            detalle.append('\n').append(getString(R.string.suscripcion_activa, Textos.dia(s.proximoCobro),
                    Textos.monedas(this, s.gastado)));
            t.secundaria(getString(R.string.darme_de_baja), () -> confirmarBaja(s, r));
        }
        return t.detalle(detalle.toString()).crear();
    }

    /**
     * Antes de suscribirse, la misma hoja que al comprar: lo que paga a la semana, al mes y al año en
     * montones que crecen (un gasto pequeño que se repite suma mucho) y, si ya tiene otras, lo que le
     * costarán todas juntas. El precio de un premio semanal no cambia con la inflación.
     */
    private void confirmarSuscripcion(Dto.Recompensa r, TiendaViewModel.Estado e) {
        long semanal = r.precio;
        for (Dto.Suscripcion s : e.suscripciones.values()) {
            if (!"CANCELADA".equals(s.estado)) {
                semanal += s.precioSemanal;
            }
        }
        long mes = Suscripciones.alMes(r.precio);
        long anio = Suscripciones.alAnio(r.precio);
        HojaCompra.Datos d = new HojaCompra.Datos();
        d.nombre = r.nombre;
        d.icono = Iconos.dibujo(r.icono, r.tipo);
        d.precio = getString(R.string.precio_semanal, Textos.monedas(this, r.precio));
        d.montones.add(new HojaCompra.Columna(r.precio, r.precio, getString(R.string.suscribirse_semana), R.color.tinta));
        d.montones.add(new HojaCompra.Columna(r.precio, mes, getString(R.string.suscribirse_mes), R.color.tinta));
        d.montones.add(new HojaCompra.Columna(r.precio, anio, getString(R.string.suscribirse_anio), R.color.acento));
        d.descripcionMontones = getString(R.string.suscribirse_montones_descripcion, Textos.monedas(this, r.precio),
                Textos.monedas(this, mes), Textos.monedas(this, anio));
        d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_calendario, R.color.area_dt_claro,
                getString(R.string.suscribirse_solo), getString(R.string.suscribirse_solo_detalle)));
        if (semanal > r.precio) {
            d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_servicios, R.color.acento_claro,
                    getString(R.string.suscribirse_todas, Textos.monedas(this, semanal)),
                    getString(R.string.suscribirse_todas_detalle, Textos.monedas(this, Suscripciones.alMes(semanal)))));
        }
        d.pregunta = getString(R.string.suscribirse_pregunta);
        d.textoSi = getString(R.string.suscribirse_si);
        d.si = () -> modelo.suscribirse(r);
        HojaCompra.mostrar(this, d);
    }

    /**
     * Recién suscrito: la misma hoja, con un solo botón. Cuándo es el próximo cobro (se paga solo),
     * lo que ha pagado hoy y que se puede dar de baja cuando quiera.
     */
    private void avisoSuscrito(Dto.Suscripcion s) {
        HojaCompra.Datos d = new HojaCompra.Datos();
        d.nombre = s.nombreRecompensa;
        d.icono = R.drawable.ic_estrella;
        TiendaViewModel.Estado e = modelo.estado().getValue();
        if (e != null) {
            for (Dto.Recompensa r : e.recompensas) {
                if (r.id == s.recompensaId) {
                    d.icono = Iconos.dibujo(r.icono, r.tipo);
                }
            }
        }
        d.precio = getString(R.string.precio_semanal, Textos.monedas(this, s.precioSemanal));
        d.tituloMontones = getString(R.string.suscrito_titulo);
        d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_calendario, R.color.area_dt_claro,
                getString(R.string.suscrito_proximo, Textos.dia(s.proximoCobro)),
                getString(R.string.suscrito_proximo_detalle)));
        d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_bellota, R.color.acento_claro,
                getString(R.string.suscrito_pagado, Textos.monedas(this, s.precioSemanal)),
                getString(R.string.suscrito_pagado_detalle, Textos.monedas(this, s.alAnio))));
        d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_devolver, R.color.area_pg_claro,
                getString(R.string.suscrito_baja), getString(R.string.suscrito_baja_detalle)));
        d.textoSi = getString(R.string.genial);
        d.unBoton = true;
        d.si = () -> { };
        HojaCompra.mostrar(this, d);
        Sonidos.tocar(this, Sonidos.LOGRO);
    }

    /**
     * Antes de darse de baja, la misma hoja: lo que se ahorra a la semana, al mes y al año (en verde) y
     * que lo de esta semana ya está pagado (salvo si estaba pausada); si lleva varias semanas, lo que ha pagado hasta hoy.
     */
    private void confirmarBaja(Dto.Suscripcion s, Dto.Recompensa r) {
        long semana = s.precioSemanal;
        long mes = Suscripciones.alMes(semana);
        long anio = Suscripciones.alAnio(semana);
        HojaCompra.Datos d = new HojaCompra.Datos();
        d.nombre = s.nombreRecompensa;
        d.icono = Iconos.dibujo(r.icono, r.tipo);
        d.precio = getString(R.string.precio_semanal, Textos.monedas(this, semana));
        d.tituloMontones = getString(R.string.baja_te_ahorras);
        d.montones.add(new HojaCompra.Columna(semana, semana, getString(R.string.suscribirse_semana), R.color.tinta));
        d.montones.add(new HojaCompra.Columna(semana, mes, getString(R.string.suscribirse_mes), R.color.tinta));
        d.montones.add(new HojaCompra.Columna(semana, anio, getString(R.string.suscribirse_anio), R.color.bien));
        d.descripcionMontones = getString(R.string.baja_montones_descripcion, Textos.monedas(this, semana),
                Textos.monedas(this, mes), Textos.monedas(this, anio));
        if (!"PAUSADA".equals(s.estado)) { // pausada por falta de saldo, esta semana no se cobró
            d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_calendario, R.color.area_dt_claro,
                    getString(R.string.baja_esta_semana), getString(R.string.baja_esta_semana_detalle)));
        }
        if (s.cobros > 1) {
            d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_grafica, R.color.acento_claro,
                    getString(R.string.baja_pagado, Textos.monedas(this, s.gastado)),
                    getString(R.string.baja_pagado_detalle, getResources().getQuantityString(R.plurals.semanas, s.cobros, s.cobros))));
        }
        d.pregunta = getString(R.string.baja_pregunta);
        d.textoSi = getString(R.string.darme_de_baja);
        d.textoNo = getString(R.string.baja_seguir);
        d.si = () -> modelo.cambiarSuscripcion(s, true);
        HojaCompra.mostrar(this, d);
    }

    private List<Tarjeta> tarjetasCompras(TiendaViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Compra c : e.compras) {
            int estado = "ENTREGADA".equals(c.estado) ? R.string.compra_entregada
                    : "CANCELADA".equals(c.estado) ? R.string.compra_cancelada : R.string.compra_pedida;
            lista.add(Tarjeta.de("c" + c.id, c.nombreRecompensa)
                    .cifraBellotas("−" + c.precioPagado)
                    .detalle(getString(estado))
                    .crear());
        }
        return lista;
    }

    /** Si ya tiene una hucha con el nombre de la recompensa (para no crear dos iguales). */
    private static boolean yaAhorraPara(Dto.Recompensa r, TiendaViewModel.Estado e) {
        for (Dto.Cuenta h : e.huchas) {
            if (r.nombre.equalsIgnoreCase(h.nombre)) {
                return true;
            }
        }
        return false;
    }

    /**
     * La pausa antes de pagar: ¿lo necesito o solo me apetece? (compra impulsiva). Dice con qué se
     * queda y, si tiene presupuesto, cómo queda su partida (RF-21).
     */
    private void confirmarCompra(Dto.Recompensa r, TiendaViewModel.Estado e, boolean pack) {
        if (e.inflacion != null && Boolean.TRUE.equals(e.inflacion.activa)) {
            // Con inflación, primero se mira cuánto ha subido para enseñárselo en la misma pausa.
            modelo.subidaPorInflacion(r, subida -> {
                if (!isFinishing() && !isDestroyed()) {
                    confirmarCompra(r, e, subida, pack);
                }
            });
        } else {
            confirmarCompra(r, e, null, pack);
        }
    }

    private void confirmarCompra(Dto.Recompensa r, TiendaViewModel.Estado e, Precios.Subida subida, boolean pack) {
        long precio = pack ? r.packPrecio : r.precio;
        HojaCompra.Datos d = new HojaCompra.Datos();
        d.nombre = pack ? getString(R.string.pack_de, String.valueOf(r.packUnidades), r.nombre) : r.nombre;
        d.icono = Iconos.dibujo(r.icono, r.tipo);
        d.precio = Textos.monedas(this, precio);
        long despues = e.saldo - precio;
        d.montones.add(new HojaCompra.Columna(e.saldo, e.saldo, getString(R.string.compra_ahora), R.color.tinta));
        d.montones.add(new HojaCompra.Columna(e.saldo, despues, getString(R.string.compra_despues), R.color.acento));
        d.descripcionMontones = getString(R.string.compra_monedero_descripcion, Textos.monedas(this, e.saldo),
                Textos.monedas(this, despues));
        d.pregunta = getString(R.string.compra_pregunta);
        d.textoSi = getString(R.string.compra_si);
        HojaCompra.Pegatina hucha = pegatinaHucha(precio, e);
        if (hucha != null) {
            d.pegatinas.add(hucha);
        }
        HojaCompra.Pegatina presupuesto = pegatinaPresupuesto(r, precio, e.presupuesto);
        if (presupuesto != null) {
            d.pegatinas.add(presupuesto);
        }
        if (subida != null && subida.ahora == r.precio && !pack) {
            d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_grafica, R.color.area_pf_claro,
                    getString(R.string.compra_inflacion, Textos.monedas(this, subida.antes), Textos.monedas(this, subida.ahora)),
                    getString(R.string.compra_inflacion_detalle, Textos.fecha(subida.desde))));
        }
        if (pack) {
            String n = String.valueOf(r.packUnidades);
            d.pegatinas.add(new HojaCompra.Pegatina(R.drawable.ic_numeros, R.color.area_pg_claro,
                    getString(R.string.compra_pack, n), getString(R.string.compra_pack_detalle, n)));
        }
        d.si = () -> modelo.comprar(r, pack);
        d.pensar = e.puedeDesear && !e.deseos.containsKey(r.id) ? () -> modelo.apuntarDeseo(r) : null;
        HojaCompra.mostrar(this, d);
    }

    /** Cómo quedaría su partida del presupuesto con la compra, o null si no hay nada que decir (RF-21). */
    private HojaCompra.Pegatina pegatinaPresupuesto(Dto.Recompensa r, long precio, Dto.Presupuesto p) {
        if (r.categoria == null) {
            return null;
        }
        Presupuestos.Aviso aviso = Presupuestos.alComprar(p, r.categoria.id, precio);
        if (aviso == Presupuestos.Aviso.SIN_PARTIDA) {
            return new HojaCompra.Pegatina(R.drawable.ic_presupuesto, R.color.acento_claro,
                    getString(R.string.compra_presupuesto_fuera, r.categoria.nombre),
                    getString(R.string.compra_presupuesto_fuera_detalle));
        }
        if (aviso == Presupuestos.Aviso.NINGUNO) {
            return null;
        }
        Dto.PartidaPresupuesto x = Presupuestos.partida(p, r.categoria.id);
        boolean sePasa = aviso == Presupuestos.Aviso.SE_PASA;
        return new HojaCompra.Pegatina(R.drawable.ic_presupuesto, sePasa ? R.color.aviso_claro : R.color.acento_claro,
                getString(sePasa ? R.string.compra_presupuesto_pasa : R.string.compra_presupuesto_poco, r.categoria.nombre),
                getString(R.string.compra_presupuesto_llevarias, Textos.numero(x.gastado + precio),
                        Textos.numero(x.limite)));
    }

    /**
     * El coste de oportunidad en su hucha más cercana: cuántas semanas más tarde la llenaría a su
     * ritmo y hacia qué fecha; sin ritmo conocido, qué parte de la meta supone.
     */
    private HojaCompra.Pegatina pegatinaHucha(long precio, TiendaViewModel.Estado e) {
        Dto.Cuenta h = e.huchaMasCercana();
        if (h == null) {
            return null;
        }
        int retraso = CosteCompra.semanasDeRetraso(precio, e.ritmo);
        int hasta = Ritmos.semanasHasta(h.meta - h.saldo, e.ritmo);
        if (retraso <= 0 || hasta < 0 || hasta + retraso > Ritmos.SEMANAS_MAXIMAS) {
            return new HojaCompra.Pegatina(R.drawable.ic_nav_huchas, R.color.area_dt_claro,
                    getString(R.string.compra_hucha_parte, Finanzas.porcentaje(precio, h.meta), h.nombre),
                    getString(R.string.compra_hucha_parte_detalle));
        }
        return new HojaCompra.Pegatina(R.drawable.ic_nav_huchas, R.color.area_dt_claro,
                getString(R.string.compra_hucha_retraso, h.nombre,
                        getResources().getQuantityString(R.plurals.semanas, retraso, retraso)),
                getString(R.string.compra_hucha_retraso_detalle, Textos.diaLargo(LocalDate.now().plusWeeks(hasta + retraso))));
    }

    private void pedirCanje(TiendaViewModel.Estado e) {
        int mpe = e.monedasPorEuro;
        Dialogos.pedirCantidad(this, getString(R.string.canjear_euros),
                getString(R.string.canjear_explicacion, Textos.monedas(this, mpe)),
                n -> {
                    long c = Finanzas.centimos(n, mpe);
                    return c >= 0 ? getString(R.string.equivale_a, Finanzas.euros(c)) : getString(R.string.no_exacto);
                },
                getString(R.string.canjear), modelo::canjear, null, null);
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_ti_monedero, R.id.monedero),
                new Guia.Paso(R.string.guia_ti_recompensas, R.id.recompensas, R.id.sin_recompensas),
                new Guia.Paso(R.string.guia_ti_inflacion, R.id.inflacion),
                new Guia.Paso(R.string.guia_ti_compras, R.id.compras, R.id.sin_compras)};
    }
}
