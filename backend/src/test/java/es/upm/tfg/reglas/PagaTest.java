package es.upm.tfg.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/**
 * Paga periódica (RF-11, CU-09): se paga una vez por periodo y solo desde que existe la regla, con
 * su parte a la hucha, recuperando atrasados hasta 52 y sin pagar si los padres desactivan la mecánica.
 */
class PagaTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioPagas pagas;

    private static LocalDate hoy() {
        return LocalDate.now(MADRID);
    }

    private ResultActions configurar(Sesion s, long hijo, String cuerpo) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/miembros/{id}/paga", hijo), cuerpo)));
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    private long hucha(Sesion adulto, long hijo, Sesion sesionHijo) throws Exception {
        activarMecanica(adulto, hijo, "HUCHA_META");
        return id(mvc.perform(con(sesionHijo, json(post(fam(sesionHijo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":1000}")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void pagaCadaSemanaConSuParteALaHuchaYUnaSolaVez() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, "1234");
        Sesion lucia = vincularHijo(adulto, hijo);
        long hucha = hucha(adulto, hijo, lucia);

        configurar(adulto, hijo, """
                {"cantidad":100,"periodicidad":"SEMANAL","dia":1,"porcentajeAhorro":30,"huchaDestinoId":%d}"""
                .formatted(hucha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(100))
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.proximaPaga").value(hoy().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).toString()));
        // Hoy no se paga nada: la regla acaba de empezar.
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy())).isZero();

        // En dos semanas hay exactamente dos lunes después de hoy.
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(2))).isEqualTo(2);
        assertThat(saldo(monedero(hijo))).isEqualTo(140);
        assertThat(saldo(hucha)).isEqualTo(60);
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(2))).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE tipo = 'PAGA' AND familia_id = ?")
                .param(adulto.familiaId()).query(Long.class).single()).isEqualTo(4);

        // La hija ve su paga, pero no la puede cambiar.
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/paga", hijo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.porcentajeAhorro").value(30));
        configurar(lucia, hijo, "{\"cantidad\":1000,\"periodicidad\":\"SEMANAL\",\"dia\":1}")
                .andExpect(status().isForbidden());

        // Quitarla deja lo pagado y no paga más.
        mvc.perform(con(adulto, delete(fam(adulto) + "/miembros/{id}/paga", hijo))).andExpect(status().isNoContent());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/paga", hijo))).andExpect(status().isNotFound());
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(4))).isZero();
        assertThat(saldo(monedero(hijo))).isEqualTo(140);
    }

    @Test
    void recuperaLosAtrasadosHasta52YLosMensualesCaenEnSuDia() throws Exception {
        Sesion adulto = registrarFamilia();
        long ana = altaHijo(adulto, "Ana", 2014, "1234");
        long pablo = altaHijo(adulto, "Pablo", 2015, "1234");
        configurar(adulto, ana, "{\"cantidad\":10,\"periodicidad\":\"SEMANAL\",\"dia\":5}").andExpect(status().isOk());
        configurar(adulto, pablo, "{\"cantidad\":50,\"periodicidad\":\"MENSUAL\",\"dia\":28}").andExpect(status().isOk());
        jdbc.sql("UPDATE regla_paga SET activa_desde = now() - interval '60 weeks' WHERE hijo_id = ?").param(ana).update();
        jdbc.sql("UPDATE regla_paga SET activa_desde = now() - interval '3 months' WHERE hijo_id = ?").param(pablo).update();

        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy())).isEqualTo(52 + 3);
        assertThat(saldo(monedero(ana))).isEqualTo(520);
        assertThat(saldo(monedero(pablo))).isEqualTo(150);
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE cuenta_destino_id = ? AND concepto LIKE 'Paga mensual del 28/%'")
                .param(monedero(pablo)).query(Long.class).single()).isEqualTo(3);
    }

    @Test
    void sinLaMecanicaNoCobraYCambiarElDiaEmpiezaDeNuevo() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, "1234");
        configurar(adulto, hijo, "{\"cantidad\":100,\"periodicidad\":\"SEMANAL\",\"dia\":3}").andExpect(status().isOk());
        jdbc.sql("UPDATE regla_paga SET activa_desde = now() - interval '3 weeks' WHERE hijo_id = ?").param(hijo).update();

        // Cambiar solo la cantidad no reinicia: se pagan las tres semanas.
        configurar(adulto, hijo, "{\"cantidad\":20,\"periodicidad\":\"SEMANAL\",\"dia\":3}").andExpect(status().isOk());
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy())).isEqualTo(3);
        // Cambiar el día sí: lo atrasado ya no cuenta.
        jdbc.sql("UPDATE regla_paga SET activa_desde = now() - interval '3 weeks' WHERE hijo_id = ?").param(hijo).update();
        configurar(adulto, hijo, "{\"cantidad\":20,\"periodicidad\":\"SEMANAL\",\"dia\":4}").andExpect(status().isOk());
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy())).isZero();

        mvc.perform(con(adulto, json(put(fam(adulto) + "/miembros/{id}/mecanicas/PAGA", hijo),
                "{\"ajuste\":\"DESACTIVADA\"}"))).andExpect(status().isOk());
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(2))).isZero();
        assertThat(saldo(monedero(hijo))).isEqualTo(60);
    }

    @Test
    void rechazaDatosQueNoEncajan() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, "1234");
        long hermano = altaHijo(adulto, "Pablo", 2015, "1234");
        Sesion pablo = vincularHijo(adulto, hermano);
        long huchaDePablo = hucha(adulto, hermano, pablo);

        configurar(adulto, hijo, "{\"cantidad\":100,\"periodicidad\":\"SEMANAL\",\"dia\":9}")
                .andExpect(status().isBadRequest());
        configurar(adulto, hijo, "{\"cantidad\":100,\"periodicidad\":\"SEMANAL\",\"dia\":1,\"porcentajeAhorro\":20}")
                .andExpect(status().isBadRequest());
        configurar(adulto, hijo, """
                {"cantidad":100,"periodicidad":"SEMANAL","dia":1,"porcentajeAhorro":20,"huchaDestinoId":%d}"""
                .formatted(huchaDePablo)).andExpect(status().isBadRequest());
        configurar(adulto, hijo, "{\"cantidad\":0,\"periodicidad\":\"MENSUAL\",\"dia\":1}")
                .andExpect(status().isBadRequest());
        configurar(adulto, adulto.miembroId(), "{\"cantidad\":100,\"periodicidad\":\"MENSUAL\",\"dia\":1}")
                .andExpect(status().isBadRequest());
        // Un hijo no ve la paga de su hermano.
        mvc.perform(con(pablo, get(fam(pablo) + "/miembros/{id}/paga", hijo))).andExpect(status().isNotFound());
        configurar(adulto, hijo, "{\"cantidad\":100,\"periodicidad\":\"MENSUAL\",\"dia\":28}").andExpect(status().isOk());
    }
}
