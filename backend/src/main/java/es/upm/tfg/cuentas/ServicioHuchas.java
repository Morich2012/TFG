package es.upm.tfg.cuentas;

import java.time.LocalDate;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Huchas con meta (RF-18): el hijo aparta dinero de su monedero para un objetivo concreto. Cada
 * hucha es una cuenta propia del libro, así que aportar y retirar son movimientos AHORRO y
 * RETIRADA_HUCHA entre dos cuentas del mismo titular (lo comprueba también el disparador).
 *
 * <p>Solo el hijo maneja sus huchas; los adultos las ven en {@code GET /cuentas}.</p>
 */
@Service
@Transactional
public class ServicioHuchas {

    /** Valor de movimiento.origen_tipo en aportaciones y retiradas. */
    static final String ORIGEN = "HUCHA";
    /** Huchas abiertas a la vez por hijo: pocas metas claras enseñan más que muchas a medias. */
    static final int MAXIMO_ABIERTAS = 5;
    private static final String ICONO_POR_DEFECTO = "hucha";

    private final CuentaRepositorio cuentas;
    private final ServicioLibro libro;
    private final ConsultasCuentas consultas;
    private final CalendarioFamilia calendario;
    private final ApplicationEventPublisher eventos;

    public ServicioHuchas(CuentaRepositorio cuentas, ServicioLibro libro, ConsultasCuentas consultas,
            CalendarioFamilia calendario, ApplicationEventPublisher eventos) {
        this.cuentas = cuentas;
        this.libro = libro;
        this.consultas = consultas;
        this.calendario = calendario;
        this.eventos = eventos;
    }

    public CuentaDto crear(UsuarioActual u, HuchaPeticion p) {
        comprobarFecha(u, p.fechaObjetivo());
        if (cuentas.countByTitularIdAndTipoAndCerradaEnIsNull(u.miembroId(), TipoCuenta.HUCHA) >= MAXIMO_ABIERTAS) {
            throw ErrorApi.estadoInvalido("Ya tienes " + MAXIMO_ABIERTAS
                    + " huchas abiertas: llena o cierra una antes de crear otra");
        }
        Cuenta c = Cuenta.hucha(u.familiaId(), u.miembroId(), p.nombre().strip(), p.meta(), p.fechaObjetivo(),
                p.icono() != null ? p.icono() : ICONO_POR_DEFECTO);
        long id = cuentas.saveAndFlush(c).getId();
        eventos.publishEvent(new HuchaCreada(u.familiaId(), id, u.miembroId()));
        return consultas.obtener(u, id);
    }

    public CuentaDto editar(UsuarioActual u, long huchaId, HuchaCambios c) {
        if (c.vacio()) {
            throw ErrorApi.datosInvalidos("No hay ningún cambio");
        }
        Cuenta h = propia(u, huchaId);
        if (c.nombre() != null) {
            h.setNombre(c.nombre().strip());
        }
        if (c.meta() != null) {
            h.setMeta(c.meta());
        }
        if (c.fechaObjetivo() != null) {
            comprobarFecha(u, c.fechaObjetivo());
            h.setFechaObjetivo(c.fechaObjetivo());
        }
        if (c.icono() != null) {
            h.setIcono(c.icono());
        }
        cuentas.saveAndFlush(h);
        return consultas.obtener(u, huchaId);
    }

    /**
     * Mueve monedas del monedero a la hucha y publica {@link AhorroRealizado}; si con ella llega a la
     * meta, también {@link MetaCumplida}.
     */
    public MovimientoDto aportar(UsuarioActual u, long huchaId, long cantidad, String clave) {
        var repetido = repetido(u, huchaId, clave);
        if (repetido != null) {
            return repetido;
        }
        Cuenta h = propia(u, huchaId);
        long monedero = monedero(u);
        long antes = h.getSaldo();
        Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), monedero, h.getId(), cantidad,
                TipoMovimiento.AHORRO, "Ahorro para «" + h.getNombre() + "»", u.miembroId())
                .originadoPor(ORIGEN, h.getId()).conClave(clave));
        eventos.publishEvent(new AhorroRealizado(u.familiaId(), h.getId(), u.miembroId(), cantidad, m.getId()));
        if (h.getMeta() != null && antes < h.getMeta() && antes + cantidad >= h.getMeta()) {
            eventos.publishEvent(new MetaCumplida(u.familiaId(), h.getId(), u.miembroId(), h.getMeta()));
        }
        return consultas.movimiento(u.familiaId(), m.getId());
    }

    /**
     * Devuelve monedas de la hucha al monedero. Una hucha bloqueada (RF-20) no deja sacar nada
     * hasta su fecha salvo que el hijo renuncie al premio por esperar.
     */
    public MovimientoDto retirar(UsuarioActual u, long huchaId, RetiradaPeticion p, String clave) {
        var repetido = repetido(u, huchaId, clave);
        if (repetido != null) {
            return repetido;
        }
        Cuenta h = propia(u, huchaId);
        if (bloqueada(u, h)) {
            if (!p.renuncia()) {
                throw new ErrorApi(CodigoError.HUCHA_BLOQUEADA,
                        "La hucha está bloqueada hasta el " + h.getBloqueadaHasta() + "; si sacas dinero pierdes el premio");
            }
            h.desbloquear();
            cuentas.saveAndFlush(h);
        }
        Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), h.getId(), monedero(u), p.cantidad(),
                TipoMovimiento.RETIRADA_HUCHA, "Retirada de «" + h.getNombre() + "»", u.miembroId())
                .originadoPor(ORIGEN, h.getId()).conClave(clave));
        return consultas.movimiento(u.familiaId(), m.getId());
    }

    /** Cierra la hucha devolviendo lo que tenga al monedero (si estaba bloqueada, se pierde el premio). */
    public void cerrar(UsuarioActual u, long huchaId) {
        Cuenta h = propia(u, huchaId);
        if (h.getSaldo() > 0) {
            libro.registrar(NuevoMovimiento.de(u.familiaId(), h.getId(), monedero(u), h.getSaldo(),
                    TipoMovimiento.RETIRADA_HUCHA, "Cierre de «" + h.getNombre() + "»", u.miembroId())
                    .originadoPor(ORIGEN, h.getId()));
        }
        h.cerrar();
        cuentas.saveAndFlush(h);
    }

    /** Hucha abierta del hijo que pregunta, bloqueada para esta transacción; si no, 404. */
    private Cuenta propia(UsuarioActual u, long huchaId) {
        return cuentas.findWithLockByIdAndFamiliaIdAndTipo(huchaId, u.familiaId(), TipoCuenta.HUCHA)
                .filter(c -> c.getTitularId() == u.miembroId() && c.getCerradaEn() == null)
                .orElseThrow(ErrorApi::noEncontrado);
    }

    private long monedero(UsuarioActual u) {
        return libro.monedero(u.familiaId(), u.miembroId()).orElseThrow(ErrorApi::noEncontrado);
    }

    private boolean bloqueada(UsuarioActual u, Cuenta h) {
        return h.getBloqueadaHasta() != null && h.getBloqueadaHasta().isAfter(calendario.hoy(u.familiaId()));
    }

    /** Si la app repite la operación con la misma Idempotency-Key, devuelve el movimiento ya hecho. */
    private MovimientoDto repetido(UsuarioActual u, long huchaId, String clave) {
        var m = libro.porClave(u.familiaId(), clave);
        if (m.isEmpty()) {
            return null;
        }
        if (!ORIGEN.equals(m.get().getOrigenTipo()) || !Long.valueOf(huchaId).equals(m.get().getOrigenId())) {
            throw ErrorApi.estadoInvalido("Esa Idempotency-Key ya se usó en otra operación");
        }
        return consultas.movimiento(u.familiaId(), m.get().getId());
    }

    private void comprobarFecha(UsuarioActual u, LocalDate fecha) {
        if (fecha != null && fecha.isBefore(calendario.hoy(u.familiaId()))) {
            throw ErrorApi.datosInvalidos("La fecha objetivo ya ha pasado");
        }
    }
}
