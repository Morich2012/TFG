package es.upm.tfg.bote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.PruebaIntegracion;

/** El Estado familiar: impuesto sobre las tareas y bote común (V19). */
class BoteComunTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private void tareaAprobada(Sesion adulto, Sesion hijo, long recompensa) throws Exception {
        mvc.perform(con(adulto, json(post(fam(adulto) + "/tareas"), """
                {"titulo":"Poner la mesa","recompensa":%d,"periodicidad":"UNICA","hijos":[%d]}"""
                .formatted(recompensa, hijo.miembroId())))).andExpect(status().isCreated());
        String hoy = mvc.perform(con(hijo, get(fam(hijo) + "/asignaciones?estado=PENDIENTE")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (Number a : JsonPath.<List<Number>>read(hoy, "$[*].id")) {
            mvc.perform(con(hijo, post(fam(hijo) + "/asignaciones/{id}/entregas", a.longValue())))
                    .andExpect(status().isCreated());
            mvc.perform(con(adulto, json(post(fam(adulto) + "/asignaciones/{id}/revisiones", a.longValue()),
                    "{\"resultado\":\"APROBADA\"}"))).andExpect(status().isCreated());
        }
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void seRetieneDeLasTareasDeQuienTieneLaMecanicaYElAdultoLoGasta() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2012, null);
        long p = altaHijo(adulto, "Pablo", 2016, null);
        Sesion lucia = vincularHijo(adulto, l);
        Sesion pablo = vincularHijo(adulto, p);

        // Sin bote, nada.
        activarMecanica(adulto, l, "ESTADO_FAMILIAR");
        mvc.perform(con(lucia, get(fam(lucia) + "/bote"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.configurado").value(false));
        mvc.perform(con(pablo, get(fam(pablo) + "/bote"))).andExpect(status().isForbidden());
        mvc.perform(con(lucia, json(put(fam(lucia) + "/bote"), "{\"nombre\":\"Pizza\",\"porcentaje\":10}")))
                .andExpect(status().isForbidden());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/bote"), "{\"nombre\":\"Pizza\",\"porcentaje\":60}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/bote"), "{\"nombre\":\"Cena de pizza\",\"porcentaje\":10,\"meta\":50}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.configurado").value(true))
                .andExpect(jsonPath("$.saldo").value(0));

        tareaAprobada(adulto, lucia, 25);
        tareaAprobada(adulto, pablo, 25);
        // 10 % de 25 = 2,5 → 2 para Lucía; Pablo no tiene la mecánica.
        assertThat(monedero(l)).isEqualTo(23);
        assertThat(monedero(p)).isEqualTo(25);
        tareaAprobada(adulto, lucia, 5);
        assertThat(monedero(l)).isEqualTo(28);

        mvc.perform(con(lucia, get(fam(lucia) + "/bote"))).andExpect(jsonPath("$.saldo").value(2))
                .andExpect(jsonPath("$.totalAportado").value(2))
                .andExpect(jsonPath("$.aportaciones[0].nombre").value("Lucía"))
                .andExpect(jsonPath("$.aportaciones.length()").value(1));
        // La cuenta del bote no sale entre las de la familia.
        mvc.perform(con(adulto, get(fam(adulto) + "/cuentas"))).andExpect(jsonPath("$[?(@.tipo == 'BOTE')]").isEmpty());

        mvc.perform(con(adulto, json(post(fam(adulto) + "/bote/gastos"), "{\"importe\":3,\"concepto\":\"Pizza\"}")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/bote/gastos"), "{\"importe\":1,\"concepto\":\"Pizza\"}")))
                .andExpect(status().isForbidden());
        mvc.perform(con(adulto, json(post(fam(adulto) + "/bote/gastos"), "{\"importe\":2,\"concepto\":\"Pizza\"}"))
                .header("Idempotency-Key", "gasto-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0)).andExpect(jsonPath("$.gastos[0].concepto").value("Pizza"))
                .andExpect(jsonPath("$.totalAportado").value(2));
        // Repetir con la misma clave no gasta otra vez.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/bote/gastos"), "{\"importe\":2,\"concepto\":\"Pizza\"}"))
                .header("Idempotency-Key", "gasto-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.gastos.length()").value(1));
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro lm WHERE lm.miembro_id = ? AND lm.logro_codigo = 'BIEN_COMUN'")
                .param(l).query(Long.class).single()).isEqualTo(1);

        // Con 0 % ya no se retiene.
        mvc.perform(con(adulto, json(put(fam(adulto) + "/bote"), "{\"nombre\":\"Cena de pizza\",\"porcentaje\":0}")))
                .andExpect(status().isOk());
        tareaAprobada(adulto, lucia, 20);
        assertThat(monedero(l)).isEqualTo(48);
    }

    @Test
    void elImpuestoRedondeaHaciaAbajo() {
        assertThat(ServicioBote.impuesto(25, 10)).isEqualTo(2);
        assertThat(ServicioBote.impuesto(5, 10)).isZero();
        assertThat(ServicioBote.impuesto(100, 50)).isEqualTo(50);
    }
}
