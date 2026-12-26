package es.upm.tfg.cuentas;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.progreso.ServicioMecanicas;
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
    private static final String ICONO_SOLIDARIA = "corazon";
    /** Bloqueo entre 1 y 26 semanas completas: lo bastante largo para notar la espera y no eterno. */
    static final int SEMANAS_BLOQUEO_MAXIMO = 26;

    private final CuentaRepositorio cuentas;
    private final ServicioLibro libro;
    private final ConsultasCuentas consultas;
    private final CalendarioFamilia calendario;
    private final ApplicationEventPublisher eventos;
    private final ServicioDesbloqueos desbloqueos;
    private final JdbcClient jdbc;
    private final ServicioMecanicas mecanicas;

    public ServicioHuchas(CuentaRepositorio cuentas, ServicioLibro libro, ConsultasCuentas consultas,
            CalendarioFamilia calendario, ApplicationEventPublisher eventos, ServicioDesbloqueos desbloqueos,
            JdbcClient jdbc, ServicioMecanicas mecanicas) {
        this.mecanicas = mecanicas;
        this.cuentas = cuentas;
        this.libro = libro;
        this.consultas = consultas;
        this.calendario = calendario;
        this.eventos = eventos;
        this.desbloqueos = desbloqueos;
        this.jdbc = jdbc;
    }

    public CuentaDto crear(UsuarioActual u, HuchaPeticion p) {
        comprobarFecha(u, p.fechaObjetivo());
        String causa = p.causa() == null ? null : p.causa().strip();
        if (causa != null) {
            if (causa.isEmpty()) {
                throw ErrorApi.datosInvalidos("Escribe para qué es la donación");
            }
            mecanicas.exigir(u, "HUCHA_SOLIDARIA");
        }
        if (cuentas.countByTitularIdAndTipoAndCerradaEnIsNull(u.miembroId(), TipoCuenta.HUCHA) >= MAXIMO_ABIERTAS) {
            throw ErrorApi.estadoInvalido("Ya tienes " + MAXIMO_ABIERTAS
                    + " huchas abiertas: llena o cierra una antes de crear otra");
        }
        Cuenta c = Cuenta.hucha(u.familiaId(), u.miembroId(), p.nombre().strip(), p.meta(), p.fechaObjetivo(),
                p.icono() != null ? p.icono() : causa != null ? ICONO_SOLIDARIA : ICONO_POR_DEFECTO, causa);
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
     * Bloquea la hucha hasta {@code hasta} (RF-20): hasta entonces no se puede sacar nada sin perder
     * el premio. El premio se fija ahora con el saldo actual, {@code floor(saldo × pb semanal ×
     * semanas completas / 10000)}, y lo que se aporte después no lo cambia (si no, bastaría con
     * bloquear la hucha vacía y llenarla el último día). Repetir con la misma fecha no cambia nada
     * (PUT); otra fecha con la hucha ya bloqueada responde 409.
     */
    public CuentaDto bloquear(UsuarioActual u, long huchaId, LocalDate hasta) {
        Cuenta h = propia(u, huchaId);
        LocalDate hoy = calendario.hoy(u.familiaId());
        if (bloqueada(u, h)) {
            if (hasta.equals(h.getBloqueadaHasta())) {
                return consultas.obtener(u, huchaId);
            }
            throw new ErrorApi(CodigoError.HUCHA_BLOQUEADA,
                    "La hucha ya está bloqueada hasta el " + h.getBloqueadaHasta());
        }
        desbloqueos.liquidarSiToca(h, hoy);
        long semanas = ChronoUnit.DAYS.between(hoy, hasta) / 7;
        if (semanas < 1 || semanas > SEMANAS_BLOQUEO_MAXIMO) {
            throw ErrorApi.datosInvalidos("Elige una fecha entre dentro de una semana y dentro de "
                    + SEMANAS_BLOQUEO_MAXIMO + " semanas");
        }
        long saldo = saldo(h);
        if (saldo <= 0) {
            throw ErrorApi.datosInvalidos("Mete algo en la hucha antes de bloquearla: el premio sale de lo que tenga");
        }
        int pbSemanal = jdbc.sql("SELECT bloqueo_pb_semanal FROM familia WHERE id = ?").param(u.familiaId())
                .query(Integer.class).single();
        int pb = (int) Math.min(10_000, pbSemanal * semanas);
        h.bloquear(hasta, pb, saldo * pb / 10_000);
        cuentas.saveAndFlush(h);
        return consultas.obtener(u, huchaId);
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
        desbloqueos.liquidarSiToca(h, calendario.hoy(u.familiaId()));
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
        desbloqueos.liquidarSiToca(h, calendario.hoy(u.familiaId()));
        long saldo = saldo(h); // con el premio, si se acaba de cobrar
        if (saldo > 0) {
            libro.registrar(NuevoMovimiento.de(u.familiaId(), h.getId(), monedero(u), saldo,
                    TipoMovimiento.RETIRADA_HUCHA, "Cierre de «" + h.getNombre() + "»", u.miembroId())
                    .originadoPor(ORIGEN, h.getId()));
        }
        h.cerrar();
        cuentas.saveAndFlush(h);
    }

    /**
     * Hucha del hijo lista para sacar dinero sin retirarlo al monedero (para donarlo): cobra el premio
     * por esperar si ya toca y responde 409 si sigue bloqueada.
     */
    Cuenta paraSacar(UsuarioActual u, long huchaId) {
        Cuenta h = propia(u, huchaId);
        desbloqueos.liquidarSiToca(h, calendario.hoy(u.familiaId()));
        if (bloqueada(u, h)) {
            throw new ErrorApi(CodigoError.HUCHA_BLOQUEADA,
                    "La hucha está bloqueada hasta el " + h.getBloqueadaHasta() + ": espera a esa fecha para donar");
        }
        return h;
    }

    /** Hucha abierta del hijo que pregunta, bloqueada para esta transacción; si no, 404. */
    private Cuenta propia(UsuarioActual u, long huchaId) {
        return cuentas.findWithLockByIdAndFamiliaIdAndTipo(huchaId, u.familiaId(), TipoCuenta.HUCHA)
                .filter(c -> c.getTitularId() == u.miembroId() && c.getCerradaEn() == null)
                .orElseThrow(ErrorApi::noEncontrado);
    }

    /** Saldo leído de la base de datos: el de la entidad no ve los movimientos de esta transacción. */
    private long saldo(Cuenta h) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(h.getId()).query(Long.class).single();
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
            throw ErrorApi.estadoInvalido("Esta operación ya se hizo con otros datos. Actualiza la pantalla y prueba otra vez");
        }
        return consultas.movimiento(u.familiaId(), m.get().getId());
    }

    private void comprobarFecha(UsuarioActual u, LocalDate fecha) {
        if (fecha != null && fecha.isBefore(calendario.hoy(u.familiaId()))) {
            throw ErrorApi.datosInvalidos("La fecha objetivo ya ha pasado");
        }
    }
}
