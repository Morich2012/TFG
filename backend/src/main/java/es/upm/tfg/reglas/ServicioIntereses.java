package es.upm.tfg.reglas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.Movimiento;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Interés de las huchas (RF-19, CU-22 y CU-23). Los adultos fijan el tipo, la modalidad y cada
 * cuánto se paga; al empezar cada periodo el sistema liquida el anterior en cada hucha abierta.
 *
 * <p><b>Base del cálculo.</b> Se usa el <em>saldo mínimo</em> que ha tenido la hucha durante el
 * periodo, como hacen muchas cuentas de ahorro: solo gana interés el dinero que ha estado ahorrado
 * todo el periodo. Así no sirve meter monedas el domingo por la noche y sacarlas el lunes, y se
 * enseña que el interés premia el tiempo, no solo la cantidad. En modalidad SIMPLE se le restan los
 * intereses ya cobrados (no generan más interés); en COMPUESTO, no. Interés =
 * floor(base × tipo_pb / 10000): si sale 0 no hay movimiento, pero el periodo queda liquidado.</p>
 *
 * <p><b>Una sola vez.</b> Cada hucha y periodo tienen su fila en {@code liquidacion}, con una clave
 * única: si el servidor se reinicia o dos procesos liquidan a la vez, no se paga dos veces. Cada
 * hucha se liquida en su propia transacción, para que un fallo en una no frene a las demás.</p>
 *
 * <p>Solo se liquida el último periodo cerrado; si el servidor está apagado varios periodos, los
 * anteriores no se recuperan (limitación conocida de la iteración 3).</p>
 */
@Service
public class ServicioIntereses {

    /** Valor de movimiento.origen_tipo en los intereses. */
    static final String ORIGEN = "LIQUIDACION";
    private static final Logger log = LoggerFactory.getLogger(ServicioIntereses.class);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M");

    private final ServicioLibro libro;
    private final CalendarioFamilia calendario;
    private final ApplicationEventPublisher eventos;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaccion;

    public ServicioIntereses(ServicioLibro libro, CalendarioFamilia calendario, ApplicationEventPublisher eventos,
            JdbcClient jdbc, PlatformTransactionManager transacciones) {
        this.libro = libro;
        this.calendario = calendario;
        this.eventos = eventos;
        this.jdbc = jdbc;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    private record Regla(int tipoPb, Modalidad modalidad, PeriodicidadRegla periodicidad, boolean activa,
            OffsetDateTime activaDesde) {
    }

    @Transactional(readOnly = true)
    public ReglaInteresDto obtener(UsuarioActual u) {
        Regla r = regla(u.familiaId());
        if (r == null) {
            throw ErrorApi.noEncontrado();
        }
        return dto(u.familiaId(), r);
    }

    /**
     * Crea o cambia la regla. Un tipo nuevo se aplica desde la próxima liquidación. Al activarla
     * (o crearla) empieza a contar desde ahora: el primer interés es el del primer periodo completo.
     */
    @Transactional
    public ReglaInteresDto configurar(UsuarioActual u, ReglaInteresDto p) {
        boolean activa = p.activa() == null || p.activa();
        jdbc.sql("""
                INSERT INTO regla_interes (familia_id, tipo_pb, modalidad, periodicidad, activa)
                VALUES (:familia, :tipo, :modalidad, :periodicidad, :activa)
                ON CONFLICT (familia_id) DO UPDATE SET
                    tipo_pb = EXCLUDED.tipo_pb, modalidad = EXCLUDED.modalidad, periodicidad = EXCLUDED.periodicidad,
                    activa = EXCLUDED.activa,
                    activa_desde = CASE WHEN regla_interes.activa THEN regla_interes.activa_desde ELSE now() END""")
                .param("familia", u.familiaId()).param("tipo", p.tipoPb()).param("modalidad", p.modalidad().name())
                .param("periodicidad", p.periodicidad().name()).param("activa", activa)
                .update();
        return dto(u.familiaId(), regla(u.familiaId()));
    }

    /** Liquida el último periodo cerrado de todas las familias con una regla activa. */
    public int liquidarPendientes() {
        List<Long> familias = jdbc.sql("SELECT familia_id FROM regla_interes WHERE activa ORDER BY familia_id")
                .query(Long.class).list();
        int pagos = 0;
        for (long familia : familias) {
            pagos += liquidarFamilia(familia, calendario.hoy(familia));
        }
        return pagos;
    }

    /**
     * Liquida en cada hucha abierta el periodo cerrado anterior a {@code hoy} (en la zona de la
     * familia). Devuelve cuántas huchas han cobrado interés.
     */
    public int liquidarFamilia(long familiaId, LocalDate hoy) {
        Regla r = regla(familiaId);
        if (r == null || !r.activa()) {
            return 0;
        }
        ZoneId zona = calendario.zona(familiaId);
        LocalDate fin = r.periodicidad().inicio(hoy);
        LocalDate inicio = r.periodicidad().anterior(fin);
        OffsetDateTime desde = inicio.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime hasta = fin.atStartOfDay(zona).toOffsetDateTime();
        if (desde.isBefore(r.activaDesde())) {
            return 0; // la regla no estaba activa todo el periodo
        }
        List<Long> huchas = jdbc.sql("""
                SELECT c.id FROM cuenta c JOIN miembro m ON m.id = c.titular_id
                 WHERE c.familia_id = ? AND c.tipo = 'HUCHA' AND c.cerrada_en IS NULL
                   AND m.dado_de_baja_en IS NULL AND c.creada_en < ?
                 ORDER BY c.id""")
                .params(familiaId, hasta).query(Long.class).list();
        int pagos = 0;
        for (long hucha : huchas) {
            try {
                Boolean pagado = transaccion.execute(e -> liquidarHucha(familiaId, hucha, r, inicio, desde, hasta));
                if (Boolean.TRUE.equals(pagado)) {
                    pagos++;
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo liquidar el interés de la hucha {} (periodo {})", hucha, inicio, e);
            }
        }
        return pagos;
    }

    private boolean liquidarHucha(long familiaId, long hucha, Regla r, LocalDate periodo, OffsetDateTime desde,
            OffsetDateTime hasta) {
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo) VALUES (?, 'INTERES', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(familiaId, hucha, periodo).query(Long.class).optional().orElse(null);
        if (liquidacion == null) {
            return false; // ya liquidada
        }
        long[] base = base(hucha, desde, hasta);
        long minimo = base[0];
        long baseCalculo = r.modalidad() == Modalidad.SIMPLE ? Math.max(0, minimo - base[1]) : minimo;
        long interes = calcular(baseCalculo, r.tipoPb());
        if (interes == 0) {
            return false;
        }
        String concepto = "Interés " + (r.modalidad() == Modalidad.SIMPLE ? "simple " : "compuesto ")
                + porcentaje(r.tipoPb()) + " % sobre " + baseCalculo + " monedas ("
                + (r.periodicidad() == PeriodicidadRegla.SEMANAL ? "semana del " : "mes del ") + periodo.format(DIA) + ")";
        Movimiento m = libro.registrar(NuevoMovimiento.de(familiaId, libro.banco(familiaId), hucha, interes,
                TipoMovimiento.INTERES, concepto, null).originadoPor(ORIGEN, liquidacion));
        long hijo = jdbc.sql("SELECT titular_id FROM cuenta WHERE id = ?").param(hucha).query(Long.class).single();
        eventos.publishEvent(new InteresLiquidado(familiaId, hucha, hijo, interes, m.getId()));
        return true;
    }

    /** floor(base × tipo_pb / 10000), la regla de cálculo del diseño (modelo-datos.md, apartado 4). */
    static long calcular(long base, int tipoPb) {
        return Math.multiplyExact(base, tipoPb) / 10_000;
    }

    /**
     * [0] saldo mínimo de la hucha durante [desde, hasta): el que tenía al empezar o el menor tras
     * cada movimiento del periodo. [1] intereses cobrados antes de {@code hasta}.
     */
    private long[] base(long hucha, OffsetDateTime desde, OffsetDateTime hasta) {
        return jdbc.sql("""
                WITH d AS (
                    SELECT creado_en, id, CASE WHEN cuenta_destino_id = :h THEN cantidad ELSE -cantidad END AS delta
                      FROM movimiento
                     WHERE (cuenta_origen_id = :h OR cuenta_destino_id = :h) AND creado_en < :hasta),
                r AS (SELECT creado_en, sum(delta) OVER (ORDER BY creado_en, id) AS saldo FROM d)
                SELECT LEAST(COALESCE((SELECT sum(delta) FROM d WHERE creado_en < :desde), 0),
                             COALESCE((SELECT min(saldo) FROM r WHERE creado_en >= :desde), 9223372036854775807))
                         AS minimo,
                       COALESCE((SELECT sum(cantidad) FROM d JOIN movimiento m USING (id)
                                  WHERE m.tipo = 'INTERES' AND m.cuenta_destino_id = :h), 0) AS intereses""")
                .param("h", hucha).param("desde", desde).param("hasta", hasta)
                .query((rs, i) -> new long[] {rs.getLong("minimo"), rs.getLong("intereses")}).single();
    }

    private Regla regla(long familiaId) {
        return jdbc.sql("SELECT tipo_pb, modalidad, periodicidad, activa, activa_desde FROM regla_interes WHERE familia_id = ?")
                .param(familiaId)
                .query((rs, i) -> new Regla(rs.getInt("tipo_pb"), Modalidad.valueOf(rs.getString("modalidad")),
                        PeriodicidadRegla.valueOf(rs.getString("periodicidad")), rs.getBoolean("activa"),
                        rs.getObject("activa_desde", OffsetDateTime.class)))
                .optional().orElse(null);
    }

    /**
     * El primer día en que se pagará interés: el siguiente cambio de periodo, salvo que el periodo
     * en curso empezara antes de activar la regla (entonces, el siguiente a ese).
     */
    private ReglaInteresDto dto(long familiaId, Regla r) {
        LocalDate proxima = null;
        if (r.activa()) {
            ZoneId zona = calendario.zona(familiaId);
            LocalDate inicio = r.periodicidad().inicio(calendario.hoy(familiaId));
            if (inicio.atStartOfDay(zona).toOffsetDateTime().isBefore(r.activaDesde())) {
                inicio = r.periodicidad().siguiente(inicio);
            }
            proxima = r.periodicidad().siguiente(inicio);
        }
        return new ReglaInteresDto(r.tipoPb(), r.modalidad(), r.periodicidad(), r.activa(), proxima);
    }

    private static String porcentaje(int tipoPb) {
        return BigDecimal.valueOf(tipoPb, 2).stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
