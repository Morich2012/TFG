package es.upm.tfg.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Adelanto de paga con comisión (V14). */
class AdelantosTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioPagas pagas;

    private static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("Europe/Madrid"));
    }

    private ResultActions pedir(Sesion hijo, long cantidad) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/adelantos"), "{\"cantidad\":%d}".formatted(cantidad))));
    }

    private ResultActions resolver(Sesion adulto, long adelanto, boolean aprobado) throws Exception {
        return mvc.perform(con(adulto, json(put(fam(adulto) + "/adelantos/{id}/resolucion", adelanto),
                "{\"aprobado\":%b}".formatted(aprobado))));
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void comisionDelDiezPorCientoRedondeadaHaciaArriba() {
        assertThat(ServicioAdelantos.comision(10)).isEqualTo(1);
        assertThat(ServicioAdelantos.comision(3)).isEqualTo(1);
        assertThat(ServicioAdelantos.comision(25)).isEqualTo(3);
        assertThat(ServicioAdelantos.comision(30)).isEqualTo(3);
    }

    @Test
    void laProximaPagaLlegaRebajadaEnLoAdelantadoMasLaComision() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        Sesion lucia = vincularHijo(adulto, hijo);

        pedir(lucia, 10).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, hijo, "ADELANTO_PAGA", "PAGA");
        // Sin paga, no hay adelanto.
        pedir(lucia, 10).andExpect(status().isConflict());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/miembros/{id}/paga", hijo),
                "{\"cantidad\":20,\"periodicidad\":\"SEMANAL\",\"dia\":1}"))).andExpect(status().isOk());

        pedir(lucia, 11).andExpect(status().isBadRequest());
        long id = id(pedir(lucia, 10).andExpect(status().isCreated())
                .andExpect(jsonPath("$.comision").value(1))
                .andExpect(jsonPath("$.aDevolver").value(11))
                .andExpect(jsonPath("$.estado").value("PEDIDO"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        pedir(lucia, 5).andExpect(status().isConflict());
        resolver(lucia, id, true).andExpect(status().isForbidden());

        mvc.perform(con(adulto, get(fam(adulto) + "/adelantos"))).andExpect(jsonPath("$[0].id").value(id));
        resolver(adulto, id, true).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("APROBADO"));
        resolver(adulto, id, false).andExpect(status().isConflict());
        assertThat(monedero(hijo)).isEqualTo(10);
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE tipo = 'ADELANTO_PAGA' AND familia_id = ?")
                .param(adulto.familiaId()).query(Long.class).single()).isEqualTo(1);

        // Primer lunes: 20 − 11 = 9. El segundo, la paga entera.
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(1))).isEqualTo(1);
        assertThat(monedero(hijo)).isEqualTo(19);
        assertThat(jdbc.sql("SELECT concepto FROM movimiento WHERE tipo = 'PAGA' AND familia_id = ?")
                .param(adulto.familiaId()).query(String.class).single()).contains("menos 11 del adelanto");
        mvc.perform(con(lucia, get(fam(lucia) + "/adelantos?estado=DEVUELTO"))).andExpect(jsonPath("$[0].id").value(id));
        assertThat(pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(2))).isEqualTo(1);
        assertThat(monedero(hijo)).isEqualTo(39);

        // Devuelto, puede pedir otro; rechazado, no cobra nada.
        long otro = id(pedir(lucia, 4).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        resolver(adulto, otro, false).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("RECHAZADO"));
        assertThat(monedero(hijo)).isEqualTo(39);
    }

    @Test
    void conLaPagaRepartidaSeDescuentaPrimeroDelMonedero() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Pablo", 2012, null);
        activarMecanica(adulto, hijo, "ADELANTO_PAGA", "PAGA", "HUCHA_META");
        Sesion pablo = vincularHijo(adulto, hijo);
        long hucha = id(mvc.perform(con(pablo, json(post(fam(pablo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":1000}")))
                .andReturn().getResponse().getContentAsString(), "$.id");
        // 20 de paga: 12 a la hucha (60 %) y 8 al monedero.
        mvc.perform(con(adulto, json(put(fam(adulto) + "/miembros/{id}/paga", hijo),
                "{\"cantidad\":20,\"periodicidad\":\"SEMANAL\",\"dia\":1,\"porcentajeAhorro\":60,\"huchaDestinoId\":%d}"
                        .formatted(hucha)))).andExpect(status().isOk());
        long id = id(pedir(pablo, 10).andReturn().getResponse().getContentAsString(), "$.id");
        resolver(adulto, id, true).andExpect(status().isOk());

        // Debe 11: 8 del monedero y 3 de la hucha.
        pagas.liquidarFamilia(adulto.familiaId(), hoy().plusWeeks(1));
        assertThat(monedero(hijo)).isEqualTo(10);
        assertThat(jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(hucha).query(Long.class).single()).isEqualTo(9);
    }
}
