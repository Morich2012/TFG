package es.upm.tfg.progreso;

import es.upm.tfg.cuentas.AhorroRealizado;
import es.upm.tfg.cuentas.EsperaCumplida;
import es.upm.tfg.cuentas.DonacionRealizada;
import es.upm.tfg.cuentas.HuchaCreada;
import es.upm.tfg.cuentas.MetaCumplida;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.presupuesto.PresupuestoCumplido;
import es.upm.tfg.retos.RetoSuperado;
import es.upm.tfg.reglas.InteresLiquidado;
import es.upm.tfg.servicios.ServicioPagado;
import es.upm.tfg.tareas.TareaAprobada;
import es.upm.tfg.tienda.CompraRealizada;
import es.upm.tfg.tienda.DeseoPensado;
import es.upm.tfg.tienda.SuscripcionCancelada;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Motor de experiencia y logros (CU-26): escucha los eventos de los demás módulos, que no saben
 * nada de él, y decide cuánta experiencia dan y qué logros abren. Se ejecuta en la misma
 * transacción que la operación: si el pago se deshace, la experiencia también.
 *
 * <p>Regla de diseño de CU-26: las tareas dan poca experiencia y los comportamientos financieros
 * mucha, para que la app no sea una máquina de puntos. Con una semana normal (tareas, ahorrar,
 * y desde los bloques siguientes presupuesto y reto) se llega al nivel 2 en unos días y al 5 en
 * tres o cuatro semanas. Los valores están juntos aquí para poder ajustarlos tras las pruebas.</p>
 */
@Component
public class MotorExperiencia {

    /** Cada tarea aprobada; solo cuentan las {@link #TAREAS_CON_EXPERIENCIA_AL_DIA} primeras del día. */
    static final int PUNTOS_TAREA = 10;
    static final int TAREAS_CON_EXPERIENCIA_AL_DIA = 3;
    /** Ahorrar algo en una semana, una vez por semana aunque se aporte muchas veces. */
    static final int PUNTOS_AHORRO_SEMANAL = 40;
    /** Llenar una hucha que lleva al menos {@link #ESPERA_MINIMA_META} abierta. */
    static final int PUNTOS_META = 100;
    static final Duration ESPERA_MINIMA_META = Duration.ofDays(7);
    /** Cada interés cobrado. */
    static final int PUNTOS_INTERES = 20;
    /** Semanas seguidas ahorrando para «Ahorrador constante». */
    static final int SEMANAS_AHORRADOR_CONSTANTE = 10;
    /** Cerrar una semana dentro del presupuesto, planificado antes de gastar. */
    static final int PUNTOS_PRESUPUESTO = 30;
    /** Semanas seguidas dentro del presupuesto para «Planificador». */
    static final int SEMANAS_PLANIFICADOR = 4;
    /** Interés total para «Diez de regalo». */
    static final long INTERES_DIEZ = 10;

    static final String TAREA_APROBADA = "TAREA_APROBADA";
    static final String AHORRO_SEMANAL = "AHORRO_SEMANAL";
    static final String META_CUMPLIDA = "META_CUMPLIDA";
    static final String INTERES_COBRADO = "INTERES_COBRADO";
    static final String PRESUPUESTO_CUMPLIDO = "PRESUPUESTO_CUMPLIDO";
    static final String RETO_SUPERADO = "RETO_SUPERADO";
    static final String ESPERA_CUMPLIDA = "ESPERA_CUMPLIDA";
    /** Mantener una hucha bloqueada hasta su fecha. */
    static final int PUNTOS_ESPERA = 50;

    private final ServicioExperiencia experiencia;
    private final CalendarioFamilia calendario;
    private final JdbcClient jdbc;
    private final Clock reloj;

    public MotorExperiencia(ServicioExperiencia experiencia, CalendarioFamilia calendario, JdbcClient jdbc,
            Clock reloj) {
        this.experiencia = experiencia;
        this.calendario = calendario;
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    @EventListener
    public void tareaAprobada(TareaAprobada e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMERA_TAREA");
        Instant inicioDelDia = calendario.hoy(e.familiaId()).atStartOfDay(calendario.zona(e.familiaId())).toInstant();
        int hoy = jdbc.sql("""
                SELECT count(*) FROM evento_experiencia
                 WHERE miembro_id = ? AND motivo = ? AND creado_en >= ?""")
                .params(e.hijoId(), TAREA_APROBADA, java.sql.Timestamp.from(inicioDelDia))
                .query(Integer.class).single();
        if (hoy < TAREAS_CON_EXPERIENCIA_AL_DIA) {
            experiencia.ganar(e.familiaId(), e.hijoId(), TAREA_APROBADA, PUNTOS_TAREA, "ASIGNACION", e.asignacionId());
        }
    }

    @EventListener
    public void compraRealizada(CompraRealizada e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMERA_COMPRA");
    }

    @EventListener
    public void deseoPensado(DeseoPensado e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "DESEO_PENSADO");
    }

    @EventListener
    public void suscripcionCancelada(SuscripcionCancelada e) {
        Long cobros = jdbc.sql("SELECT count(*) FROM compra WHERE suscripcion_id = ? AND estado <> 'CANCELADA'")
                .param(e.suscripcionId()).query(Long.class).single();
        if (cobros > 0) {
            experiencia.conceder(e.familiaId(), e.hijoId(), "SIN_ATADURAS");
        }
    }

    @EventListener
    public void servicioPagado(ServicioPagado e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMER_SERVICIO");
    }

    @EventListener
    public void donacionRealizada(DonacionRealizada e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMERA_DONACION");
    }

    @EventListener
    public void huchaCreada(HuchaCreada e) {
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMERA_HUCHA");
    }

    /** Ahorrar cuenta una vez por semana (de lunes a domingo, en la zona de la familia). */
    @EventListener
    public void ahorroRealizado(AhorroRealizado e) {
        LocalDate lunes = calendario.inicioSemana(e.familiaId());
        if (experiencia.ganar(e.familiaId(), e.hijoId(), AHORRO_SEMANAL, PUNTOS_AHORRO_SEMANAL, "SEMANA",
                lunes.toEpochDay())
                && semanasSeguidasAhorrando(e.hijoId(), lunes) >= SEMANAS_AHORRADOR_CONSTANTE) {
            experiencia.conceder(e.familiaId(), e.hijoId(), "AHORRADOR_CONSTANTE");
        }
    }

    /**
     * Llenar una hucha solo cuenta si lleva al menos una semana abierta: si no, bastaría con crear
     * una hucha con meta 1 y meter una moneda. Ahorrar para una meta es esperar.
     */
    @EventListener
    public void metaCumplida(MetaCumplida e) {
        Instant creada = jdbc.sql("SELECT creada_en FROM cuenta WHERE id = ?").param(e.huchaId())
                .query(java.sql.Timestamp.class).single().toInstant();
        if (creada.plus(ESPERA_MINIMA_META).isAfter(reloj.instant())) {
            return;
        }
        experiencia.ganar(e.familiaId(), e.hijoId(), META_CUMPLIDA, PUNTOS_META, "HUCHA", e.huchaId());
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMERA_META");
    }

    @EventListener
    public void interesLiquidado(InteresLiquidado e) {
        experiencia.ganar(e.familiaId(), e.hijoId(), INTERES_COBRADO, PUNTOS_INTERES, "MOVIMIENTO", e.movimientoId());
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMER_INTERES");
        long total = jdbc.sql("""
                SELECT coalesce(sum(m.cantidad), 0) FROM movimiento m JOIN cuenta c ON c.id = m.cuenta_destino_id
                 WHERE m.tipo = 'INTERES' AND c.titular_id = ?""")
                .param(e.hijoId()).query(Long.class).single();
        if (total >= INTERES_DIEZ) {
            experiencia.conceder(e.familiaId(), e.hijoId(), "INTERES_10");
        }
    }

    /** Hucha bloqueada que llega a su fecha sin tocarla: gratificación diferida (RF-20). */
    @EventListener
    public void esperaCumplida(EsperaCumplida e) {
        experiencia.ganar(e.familiaId(), e.hijoId(), ESPERA_CUMPLIDA, PUNTOS_ESPERA, "LIQUIDACION", e.liquidacionId());
        experiencia.conceder(e.familiaId(), e.hijoId(), "ESPERA_CUMPLIDA");
    }

    /** La experiencia de un reto la fija el reto al proponerse ({@code ServicioRetos.PUNTOS_RETO}). */
    @EventListener
    public void retoSuperado(RetoSuperado e) {
        experiencia.ganar(e.familiaId(), e.hijoId(), RETO_SUPERADO, e.puntos(), "RETO", e.retoId());
        experiencia.conceder(e.familiaId(), e.hijoId(), "PRIMER_RETO");
    }

    /** Las semanas se cierran en orden, así que las seguidas se cuentan hacia atrás desde esta. */
    @EventListener
    public void presupuestoCumplido(PresupuestoCumplido e) {
        experiencia.ganar(e.familiaId(), e.hijoId(), PRESUPUESTO_CUMPLIDO, PUNTOS_PRESUPUESTO, "PRESUPUESTO",
                e.presupuestoId());
        experiencia.conceder(e.familiaId(), e.hijoId(), "SEMANA_EN_PRESUPUESTO");
        Set<LocalDate> semanas = new HashSet<>(jdbc.sql("""
                SELECT p.semana FROM evento_experiencia ev JOIN presupuesto p ON p.id = ev.origen_id
                 WHERE ev.miembro_id = ? AND ev.motivo = ? AND ev.origen_tipo = 'PRESUPUESTO'""")
                .params(e.hijoId(), PRESUPUESTO_CUMPLIDO).query(LocalDate.class).list());
        int seguidas = 0;
        for (LocalDate s = e.semana(); semanas.contains(s); s = s.minusWeeks(1)) {
            seguidas++;
        }
        if (seguidas >= SEMANAS_PLANIFICADOR) {
            experiencia.conceder(e.familiaId(), e.hijoId(), "CUATRO_SEMANAS_PRESUPUESTO");
        }
    }

    /** Semanas seguidas con ahorro, contando hacia atrás desde la del lunes {@code lunes}. */
    private int semanasSeguidasAhorrando(long hijoId, LocalDate lunes) {
        Set<Long> semanas = new HashSet<>(jdbc.sql("""
                SELECT origen_id FROM evento_experiencia WHERE miembro_id = ? AND motivo = ?""")
                .params(hijoId, AHORRO_SEMANAL).query(Long.class).list());
        int seguidas = 0;
        for (LocalDate s = lunes; semanas.contains(s.toEpochDay()); s = s.minusWeeks(1)) {
            seguidas++;
        }
        return seguidas;
    }
}
