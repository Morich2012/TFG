package es.upm.tfg.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/**
 * Interés de las huchas (RF-19, CU-22, CU-23). La liquidación se llama con una fecha futura: el
 * libro no deja cambiar la fecha de un movimiento, así que se adelanta el "hoy" de la liquidación.
 */
class InteresesTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioIntereses intereses;

    private static LocalDate hoy() {
        return LocalDate.now(MADRID);
    }

    /** Un día de la semana que viene: el periodo cerrado es esta... no, la siguiente a la de hoy. */
    private static LocalDate dentroDeDosSemanas() {
        return hoy().plusWeeks(2);
    }

    private void configurar(Sesion adulto, String cuerpo) throws Exception {
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/interes"), cuerpo))).andExpect(status().isOk());
    }

    private long huchaCon(Sesion adulto, long hijo, Sesion sesionHijo, long cantidad) throws Exception {
        activarMecanica(adulto, hijo, "HUCHA_META", "INTERES_SIMPLE", "INTERES_COMPUESTO");
        ingresar(adulto, hijo, cantidad);
        long hucha = id(mvc.perform(con(sesionHijo, json(post(fam(sesionHijo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":1000}")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(sesionHijo, json(post(fam(sesionHijo) + "/huchas/{id}/aportaciones", hucha),
                "{\"cantidad\":%d}".formatted(cantidad)))).andExpect(status().isCreated());
        return hucha;
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }

    @Test
    void elCalculoRedondeaHaciaAbajo() {
        assertThat(ServicioIntereses.calcular(150, 200)).isEqualTo(3);   // 2 % de 150
        assertThat(ServicioIntereses.calcular(49, 200)).isZero();        // 0,98 -> 0
        assertThat(ServicioIntereses.calcular(1000, 150)).isEqualTo(15); // 1,5 % de 1000
    }

    @Test
    void soloLosAdultosConfiguranElInteresYTodosLoVen() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        mvc.perform(con(lucia, get(fam(lucia) + "/reglas/interes"))).andExpect(status().isNotFound());
        mvc.perform(con(lucia, json(put(fam(lucia) + "/reglas/interes"),
                "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}")))
                .andExpect(status().isForbidden());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/interes"),
                "{\"tipoPb\":0,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}")))
                .andExpect(status().isBadRequest());
        configurar(adulto, "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}");

        // La primera semana completa empieza el lunes que viene y se paga el lunes siguiente.
        LocalDate lunes = hoy().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        mvc.perform(con(lucia, get(fam(lucia) + "/reglas/interes")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoPb").value(200))
                .andExpect(jsonPath("$.modalidad").value("SIMPLE"))
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.proximaLiquidacion").value(lunes.plusWeeks(1).toString()));
    }

    @Test
    void noSePagaUnPeriodoEnElQueLaReglaNoEstabaActiva() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 150);
        configurar(adulto, "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}");
        // El lunes que viene se cerraría esta semana, que empezó antes de crear la regla.
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(1))).isZero();
        assertThat(saldo(hucha)).isEqualTo(150);
    }

    @Test
    void elInteresSimpleSePagaUnaVezPorPeriodoYNoGeneraInteres() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 150);
        configurar(adulto, "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}");

        LocalDate dia = dentroDeDosSemanas();
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), dia)).isEqualTo(1);
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), dia)).isZero(); // no se paga dos veces
        assertThat(saldo(hucha)).isEqualTo(153);
        String concepto = jdbc.sql("SELECT concepto FROM movimiento WHERE cuenta_destino_id = ? AND tipo = 'INTERES'")
                .param(hucha).query(String.class).single();
        assertThat(concepto).startsWith("Interés simple 2 % sobre 150 bellotas (semana del ");

        // La semana siguiente, en simple, la base sigue siendo 150 (los 3 de interés no cuentan).
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), dia.plusWeeks(1))).isEqualTo(1);
        assertThat(saldo(hucha)).isEqualTo(156);
        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha)))
                .andExpect(jsonPath("$.interesGenerado").value(6));
        // El interés sale del banco: la familia sigue sumando cero.
        long total = jdbc.sql("SELECT sum(saldo) FROM cuenta WHERE familia_id = ?").param(adulto.familiaId())
                .query(Long.class).single();
        assertThat(total).isZero();
    }

    @Test
    void elInteresCompuestoCalculaSobreTodoElSaldo() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 1000);
        configurar(adulto, "{\"tipoPb\":1000,\"modalidad\":\"COMPUESTO\",\"periodicidad\":\"SEMANAL\"}");
        LocalDate dia = dentroDeDosSemanas();
        intereses.liquidarFamilia(adulto.familiaId(), dia);
        intereses.liquidarFamilia(adulto.familiaId(), dia.plusWeeks(1));
        assertThat(saldo(hucha)).isEqualTo(1210); // 1000 -> 1100 -> 1210
    }

    @Test
    void siElServidorEstuvoParadoSeRecuperanLosPeriodosAtrasadosEnOrden() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 1000);
        configurar(adulto, "{\"tipoPb\":1000,\"modalidad\":\"COMPUESTO\",\"periodicidad\":\"SEMANAL\"}");
        // Nadie liquidó en tres semanas: una sola pasada paga las tres, cada una sobre el saldo con
        // el interés de las anteriores, aunque ese interés se haya pagado hoy.
        LocalDate dia = hoy().plusWeeks(4);
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), dia)).isEqualTo(3);
        assertThat(saldo(hucha)).isEqualTo(1331); // 1000 -> 1100 -> 1210 -> 1331
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), dia)).isZero();
    }

    @Test
    void enSimpleLosPeriodosAtrasadosNoGeneranInteresEntreSi() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 1000);
        configurar(adulto, "{\"tipoPb\":1000,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}");
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(4))).isEqualTo(3);
        assertThat(saldo(hucha)).isEqualTo(1300);
    }

    @Test
    void soloGanaInteresElDineroQueHaEstadoTodoElPeriodo() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 100);
        configurar(adulto, "{\"tipoPb\":1000,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}");
        LocalDate dia = dentroDeDosSemanas();
        LocalDate lunesPeriodo = dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);

        // A mitad del periodo liquidado se sacan 60 y el domingo se vuelven a meter: el mínimo es 40.
        long monedero = jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
        mover(adulto.familiaId(), hucha, monedero, 60, "RETIRADA_HUCHA", lunesPeriodo.plusDays(2));
        mover(adulto.familiaId(), monedero, hucha, 60, "AHORRO", lunesPeriodo.plusDays(6));

        intereses.liquidarFamilia(adulto.familiaId(), dia);
        assertThat(saldo(hucha)).isEqualTo(104); // 10 % de 40, no de 100
    }

    @Test
    void sinReglaActivaNoSePaga() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = huchaCon(adulto, hijo, lucia, 500);
        configurar(adulto, "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"MENSUAL\",\"activa\":false}");
        assertThat(intereses.liquidarFamilia(adulto.familiaId(), hoy().plusMonths(3))).isZero();
        assertThat(saldo(hucha)).isEqualTo(500);
        mvc.perform(con(adulto, get(fam(adulto) + "/reglas/interes")))
                .andExpect(jsonPath("$.activa").value(false))
                .andExpect(jsonPath("$.proximaLiquidacion").doesNotExist());
    }

    /** Movimiento con fecha elegida, como si se hubiera hecho ese día al mediodía. */
    private void mover(long familia, long origen, long destino, long cantidad, String tipo, LocalDate dia) {
        jdbc.sql("""
                INSERT INTO movimiento (familia_id, cuenta_origen_id, cuenta_destino_id, cantidad, tipo, concepto, creado_en)
                VALUES (?, ?, ?, ?, ?, 'prueba', ?)""")
                .params(familia, origen, destino, cantidad, tipo, OffsetDateTime.of(dia.atTime(12, 0),
                        MADRID.getRules().getOffset(dia.atTime(12, 0))))
                .update();
    }
}
