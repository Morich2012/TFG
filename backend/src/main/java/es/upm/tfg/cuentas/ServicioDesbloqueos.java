package es.upm.tfg.cuentas;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.familia.CalendarioFamilia;

/**
 * Fin de los bloqueos de hucha (RF-20, actor Sistema): al llegar la fecha, paga el premio prometido
 * con un movimiento {@code BONIFICACION_BLOQUEO} del banco a la hucha, quita el bloqueo y publica
 * {@link EsperaCumplida}. Cada hucha se liquida una sola vez (fila {@code DESBLOQUEO_HUCHA} en
 * {@code liquidacion}) y en su propia transacción, para que un fallo no pare a las demás.
 */
@Service
public class ServicioDesbloqueos {

    private static final Logger log = LoggerFactory.getLogger(ServicioDesbloqueos.class);

    private final CuentaRepositorio cuentas;
    private final ServicioLibro libro;
    private final CalendarioFamilia calendario;
    private final JdbcClient jdbc;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transaccion;

    public ServicioDesbloqueos(CuentaRepositorio cuentas, ServicioLibro libro, CalendarioFamilia calendario,
            JdbcClient jdbc, ApplicationEventPublisher eventos, PlatformTransactionManager transacciones) {
        this.cuentas = cuentas;
        this.libro = libro;
        this.calendario = calendario;
        this.jdbc = jdbc;
        this.eventos = eventos;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    /** Las huchas de todas las familias cuya fecha de bloqueo ya ha llegado en su zona horaria. */
    public int liquidarPendientes() {
        List<Long> familias = jdbc.sql("""
                SELECT DISTINCT familia_id FROM cuenta
                 WHERE tipo = 'HUCHA' AND bloqueada_hasta IS NOT NULL AND cerrada_en IS NULL""")
                .query(Long.class).list();
        int n = 0;
        for (long f : familias) {
            n += liquidarFamilia(f, calendario.hoy(f));
        }
        return n;
    }

    public int liquidarFamilia(long familiaId, LocalDate hoy) {
        List<Long> ids = jdbc.sql("""
                SELECT c.id FROM cuenta c JOIN miembro m ON m.id = c.titular_id
                 WHERE c.familia_id = ? AND c.tipo = 'HUCHA' AND c.bloqueada_hasta <= ?
                   AND c.cerrada_en IS NULL AND m.dado_de_baja_en IS NULL
                 ORDER BY c.bloqueada_hasta, c.id""")
                .params(familiaId, hoy).query(Long.class).list();
        int n = 0;
        for (long id : ids) {
            try {
                if (Boolean.TRUE.equals(transaccion.execute(t -> liquidar(familiaId, id, hoy)))) {
                    n++;
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo desbloquear la hucha {}", id, e);
            }
        }
        return n;
    }

    private boolean liquidar(long familiaId, long huchaId, LocalDate hoy) {
        Cuenta h = cuentas.findWithLockByIdAndFamiliaIdAndTipo(huchaId, familiaId, TipoCuenta.HUCHA).orElse(null);
        return h != null && liquidarSiToca(h, hoy);
    }

    /**
     * Si la fecha de bloqueo de {@code h} (ya bloqueada con {@code FOR UPDATE}) ha llegado, paga y
     * quita el bloqueo. Lo usan también retirar y cerrar, para que el hijo que saca su dinero el
     * mismo día de la fecha no pierda el premio por adelantarse a la liquidación horaria.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean liquidarSiToca(Cuenta h, LocalDate hoy) {
        if (h.getBloqueadaHasta() == null || h.getBloqueadaHasta().isAfter(hoy) || h.getCerradaEn() != null) {
            return false;
        }
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo)
                VALUES (?, 'DESBLOQUEO_HUCHA', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(h.getFamiliaId(), h.getId(), h.getBloqueadaHasta()).query(Long.class).optional().orElse(null);
        Long movimiento = null;
        if (liquidacion != null && h.getBonificacionPrometida() > 0) {
            String concepto = "Premio por esperar: «" + h.getNombre() + "»";
            movimiento = libro.registrar(NuevoMovimiento.de(h.getFamiliaId(), libro.banco(h.getFamiliaId()), h.getId(),
                    h.getBonificacionPrometida(), TipoMovimiento.BONIFICACION_BLOQUEO,
                    concepto.length() > 140 ? concepto.substring(0, 140) : concepto, null)
                    .originadoPor("LIQUIDACION", liquidacion)).getId();
        }
        h.desbloquear();
        cuentas.saveAndFlush(h);
        if (liquidacion != null) {
            eventos.publishEvent(new EsperaCumplida(h.getFamiliaId(), h.getTitularId(), h.getId(), liquidacion,
                    movimiento));
        }
        return liquidacion != null;
    }
}
