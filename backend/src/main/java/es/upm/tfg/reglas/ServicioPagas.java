package es.upm.tfg.reglas;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.Rol;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Paga periódica de cada hijo (RF-11, CU-09): una cantidad cada semana o cada mes, en el día que
 * eligen los padres, y si quieren una parte va directa a una hucha («págate a ti primero»).
 *
 * <p><b>Cuándo se paga.</b> Al empezar el día de paga, en la zona de la familia. Solo cuentan los
 * días de paga posteriores a la activación de la regla; si el servidor estuvo parado, se pagan los
 * atrasados en orden, hasta {@link ServicioIntereses#MAXIMO_PERIODOS_ATRASADOS}. Cambiar la
 * periodicidad o el día empieza a contar de nuevo, para no pagar dos veces la misma semana o mes.</p>
 *
 * <p><b>Una sola vez.</b> Cada hijo y periodo (la semana o el mes del día de paga) tienen su fila en
 * {@code liquidacion}; cada pago va en su propia transacción.</p>
 *
 * <p><b>Reparto.</b> La parte de ahorro es floor(cantidad × porcentaje / 100) y entra en la hucha
 * con un movimiento PAGA del banco a la hucha; el resto, al monedero. Si la hucha ya está cerrada,
 * todo va al monedero. Solo cobra el hijo con la mecánica PAGA activa (los padres pueden
 * desactivarla); si no la tiene, el periodo se da por liquidado sin pago.</p>
 *
 * <p><b>Adelanto.</b> Si el hijo tiene un adelanto aprobado ({@link ServicioAdelantos}), la paga entra
 * rebajada en lo adelantado más la comisión, primero de la parte del monedero y luego de la de la hucha,
 * y el adelanto queda devuelto. Como se pide como mucho la mitad de la paga, siempre cabe.</p>
 */
@Service
public class ServicioPagas {

    static final String ORIGEN = ServicioIntereses.ORIGEN;
    private static final Logger log = LoggerFactory.getLogger(ServicioPagas.class);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M");

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final ServicioLibro libro;
    private final CalendarioFamilia calendario;
    private final ServicioMecanicas mecanicas;
    private final TransactionTemplate transaccion;

    public ServicioPagas(JdbcClient jdbc, ServicioFamilia familia, ServicioLibro libro, CalendarioFamilia calendario,
            ServicioMecanicas mecanicas, PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.libro = libro;
        this.calendario = calendario;
        this.mecanicas = mecanicas;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    private record Regla(long hijoId, long familiaId, long cantidad, PeriodicidadRegla periodicidad, int dia,
            int porcentajeAhorro, Long huchaDestinoId, boolean activa, OffsetDateTime activaDesde) {
    }

    /** Un adulto ve la de cualquier hijo; un hijo, solo la suya (si no, 404). */
    @Transactional(readOnly = true)
    public ReglaPagaDto obtener(UsuarioActual u, long hijoId) {
        if (!u.esAdulto() && hijoId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        hijo(u, hijoId);
        Regla r = regla(hijoId);
        if (r == null) {
            throw ErrorApi.noEncontrado();
        }
        return dto(r);
    }

    /**
     * Crea o cambia la paga. Con ahorro, la hucha tiene que ser una hucha abierta del propio hijo.
     * Al crearla, activarla o cambiar cuándo se paga, empieza a contar desde ahora.
     */
    @Transactional
    public ReglaPagaDto configurar(UsuarioActual u, long hijoId, ReglaPagaDto p) {
        hijo(u, hijoId);
        if (p.periodicidad() == PeriodicidadRegla.SEMANAL && p.dia() > 7) {
            throw ErrorApi.datosInvalidos("En una paga semanal el día va de 1 (lunes) a 7 (domingo)");
        }
        int ahorro = p.porcentajeAhorro() == null ? 0 : p.porcentajeAhorro();
        Long hucha = ahorro == 0 ? null : p.huchaDestinoId();
        if (ahorro > 0) {
            if (hucha == null) {
                throw ErrorApi.datosInvalidos("Para ahorrar una parte de la paga hay que elegir la hucha");
            }
            boolean suya = jdbc.sql("""
                    SELECT count(*) FROM cuenta
                     WHERE id = ? AND familia_id = ? AND titular_id = ? AND tipo = 'HUCHA' AND cerrada_en IS NULL""")
                    .params(hucha, u.familiaId(), hijoId).query(Long.class).single() > 0;
            if (!suya) {
                throw ErrorApi.datosInvalidos("La hucha no es una hucha abierta de este hijo");
            }
        }
        boolean activa = p.activa() == null || p.activa();
        jdbc.sql("""
                INSERT INTO regla_paga (hijo_id, familia_id, cantidad, periodicidad, dia, porcentaje_ahorro,
                                        hucha_destino_id, activa)
                VALUES (:hijo, :familia, :cantidad, :periodicidad, :dia, :ahorro, :hucha, :activa)
                ON CONFLICT (hijo_id) DO UPDATE SET
                    cantidad = EXCLUDED.cantidad, periodicidad = EXCLUDED.periodicidad, dia = EXCLUDED.dia,
                    porcentaje_ahorro = EXCLUDED.porcentaje_ahorro, hucha_destino_id = EXCLUDED.hucha_destino_id,
                    activa = EXCLUDED.activa,
                    activa_desde = CASE
                        WHEN regla_paga.activa AND regla_paga.periodicidad = EXCLUDED.periodicidad
                             AND regla_paga.dia = EXCLUDED.dia THEN regla_paga.activa_desde
                        ELSE now() END""")
                .param("hijo", hijoId).param("familia", u.familiaId()).param("cantidad", p.cantidad())
                .param("periodicidad", p.periodicidad().name()).param("dia", p.dia()).param("ahorro", ahorro)
                .param("hucha", hucha).param("activa", activa)
                .update();
        return dto(regla(hijoId));
    }

    /** Deja de pagarla. Lo ya pagado se queda en el libro. Si no había, no hace nada. */
    @Transactional
    public void quitar(UsuarioActual u, long hijoId) {
        hijo(u, hijoId);
        jdbc.sql("DELETE FROM regla_paga WHERE hijo_id = ? AND familia_id = ?").params(hijoId, u.familiaId()).update();
    }

    /** Paga lo pendiente de todas las familias. Devuelve cuántos pagos se han hecho. */
    public int liquidarPendientes() {
        List<Long> familias = jdbc.sql("SELECT DISTINCT familia_id FROM regla_paga WHERE activa ORDER BY familia_id")
                .query(Long.class).list();
        int pagos = 0;
        for (long f : familias) {
            pagos += liquidarFamilia(f, calendario.hoy(f));
        }
        return pagos;
    }

    /** Paga a cada hijo de la familia los días de paga hasta {@code hoy} (incluido) que falten. */
    public int liquidarFamilia(long familiaId, LocalDate hoy) {
        List<Regla> reglas = jdbc.sql("""
                SELECT r.hijo_id, r.familia_id, r.cantidad, r.periodicidad, r.dia, r.porcentaje_ahorro,
                       r.hucha_destino_id, r.activa, r.activa_desde
                  FROM regla_paga r JOIN miembro m ON m.id = r.hijo_id
                 WHERE r.familia_id = ? AND r.activa AND m.dado_de_baja_en IS NULL ORDER BY r.hijo_id""")
                .param(familiaId).query((rs, i) -> regla(rs)).list();
        ZoneId zona = calendario.zona(familiaId);
        int pagos = 0;
        for (Regla r : reglas) {
            for (LocalDate dia : diasDePaga(r, zona, hoy)) {
                try {
                    if (Boolean.TRUE.equals(transaccion.execute(e -> pagar(r, dia)))) {
                        pagos++;
                    }
                } catch (RuntimeException e) {
                    log.warn("No se pudo pagar la paga del hijo {} del día {}", r.hijoId(), dia, e);
                }
            }
        }
        return pagos;
    }

    /** Días de paga desde la activación (sin contar el instante de activar) hasta hoy, los últimos 52. */
    private static List<LocalDate> diasDePaga(Regla r, ZoneId zona, LocalDate hoy) {
        List<LocalDate> dias = new ArrayList<>();
        LocalDate dia = primerDiaDePaga(r, r.activaDesde().atZoneSameInstant(zona).toLocalDate());
        if (dia.atStartOfDay(zona).toOffsetDateTime().isBefore(r.activaDesde())) {
            dia = r.periodicidad().siguiente(dia);
        }
        for (; !dia.isAfter(hoy); dia = r.periodicidad().siguiente(dia)) {
            dias.add(dia);
        }
        int maximo = ServicioIntereses.MAXIMO_PERIODOS_ATRASADOS;
        return dias.size() > maximo ? dias.subList(dias.size() - maximo, dias.size()) : dias;
    }

    /** El primer día de paga que cae en {@code desde} o después. */
    static LocalDate primerDiaDePaga(PeriodicidadRegla periodicidad, int diaRegla, LocalDate desde) {
        if (periodicidad == PeriodicidadRegla.SEMANAL) {
            return desde.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(diaRegla)));
        }
        LocalDate esteMes = desde.withDayOfMonth(diaRegla);
        return esteMes.isBefore(desde) ? esteMes.plusMonths(1) : esteMes;
    }

    private static LocalDate primerDiaDePaga(Regla r, LocalDate desde) {
        return primerDiaDePaga(r.periodicidad(), r.dia(), desde);
    }

    private boolean pagar(Regla r, LocalDate dia) {
        LocalDate periodo = r.periodicidad().inicio(dia);
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo) VALUES (?, 'PAGA', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(r.familiaId(), r.hijoId(), periodo).query(Long.class).optional().orElse(null);
        if (liquidacion == null || !mecanicas.activa(r.hijoId(), "PAGA")) {
            return false;
        }
        long banco = libro.banco(r.familiaId());
        long monedero = libro.monedero(r.familiaId(), r.hijoId()).orElseThrow();
        String concepto = "Paga " + (r.periodicidad() == PeriodicidadRegla.SEMANAL ? "semanal" : "mensual")
                + " del " + dia.format(DIA);
        long ahorro = r.cantidad() * r.porcentajeAhorro() / 100;
        boolean huchaAbierta = ahorro > 0 && r.huchaDestinoId() != null && jdbc.sql(
                "SELECT count(*) FROM cuenta WHERE id = ? AND cerrada_en IS NULL")
                .param(r.huchaDestinoId()).query(Long.class).single() > 0;
        if (!huchaAbierta) {
            ahorro = 0;
        }
        // Adelanto aprobado (V14): se descuenta de esta paga, primero de la parte del monedero.
        long alMonedero = r.cantidad() - ahorro;
        var adelanto = jdbc.sql("""
                SELECT id, cantidad + comision AS deuda FROM adelanto_paga
                 WHERE hijo_id = ? AND estado = 'APROBADO' FOR UPDATE""")
                .param(r.hijoId()).query().listOfRows().stream().findFirst();
        if (adelanto.isPresent()) {
            long deuda = ((Number) adelanto.get().get("deuda")).longValue();
            long delMonedero = Math.min(deuda, alMonedero);
            alMonedero -= delMonedero;
            ahorro -= Math.min(deuda - delMonedero, ahorro);
            concepto += " (menos " + deuda + " del adelanto)";
            jdbc.sql("""
                    UPDATE adelanto_paga SET estado = 'DEVUELTO', liquidacion_id = ?, devuelto_en = now() WHERE id = ?""")
                    .params(liquidacion, adelanto.get().get("id")).update();
        }
        if (ahorro > 0) {
            libro.registrar(NuevoMovimiento.de(r.familiaId(), banco, r.huchaDestinoId(), ahorro, TipoMovimiento.PAGA,
                    concepto + " (" + r.porcentajeAhorro() + " % a la hucha)", null).originadoPor(ORIGEN, liquidacion));
        }
        if (alMonedero > 0) {
            libro.registrar(NuevoMovimiento.de(r.familiaId(), banco, monedero, alMonedero,
                    TipoMovimiento.PAGA, concepto, null).originadoPor(ORIGEN, liquidacion));
        }
        return true;
    }

    private Miembro hijo(UsuarioActual u, long hijoId) {
        Miembro m = familia.miembroDeLaFamilia(u, hijoId);
        if (m.getRol() != Rol.HIJO) {
            throw ErrorApi.datosInvalidos("La paga es solo para los hijos");
        }
        return m;
    }

    private Regla regla(long hijoId) {
        return jdbc.sql("""
                SELECT hijo_id, familia_id, cantidad, periodicidad, dia, porcentaje_ahorro, hucha_destino_id,
                       activa, activa_desde
                  FROM regla_paga WHERE hijo_id = ?""")
                .param(hijoId).query((rs, i) -> regla(rs)).optional().orElse(null);
    }

    private static Regla regla(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Regla(rs.getLong("hijo_id"), rs.getLong("familia_id"), rs.getLong("cantidad"),
                PeriodicidadRegla.valueOf(rs.getString("periodicidad")), rs.getInt("dia"),
                rs.getInt("porcentaje_ahorro"), rs.getObject("hucha_destino_id", Long.class), rs.getBoolean("activa"),
                rs.getObject("activa_desde", OffsetDateTime.class));
    }

    /** El próximo día de paga: el primero después de hoy (el de hoy ya se ha pagado al empezar el día). */
    private ReglaPagaDto dto(Regla r) {
        LocalDate proxima = null;
        if (r.activa()) {
            ZoneId zona = calendario.zona(r.familiaId());
            LocalDate desde = calendario.hoy(r.familiaId()).plusDays(1);
            LocalDate activacion = r.activaDesde().atZoneSameInstant(zona).toLocalDate().plusDays(1);
            proxima = primerDiaDePaga(r, desde.isAfter(activacion) ? desde : activacion);
        }
        return new ReglaPagaDto(r.cantidad(), r.periodicidad(), r.dia(), r.porcentajeAhorro(), r.huchaDestinoId(),
                r.activa(), proxima);
    }
}
