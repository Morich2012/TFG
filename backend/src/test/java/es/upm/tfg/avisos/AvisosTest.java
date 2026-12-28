package es.upm.tfg.avisos;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.PruebaIntegracion;

/** Avisos para las notificaciones locales. */
class AvisosTest extends PruebaIntegracion {

    @Test
    void cadaUnoVeLoQueLeToca() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2014, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        String desde = OffsetDateTime.now().minusMinutes(1).toString();

        mvc.perform(con(adulto, json(post(fam(adulto) + "/tareas"), """
                {"titulo":"Poner la mesa","recompensa":10,"periodicidad":"UNICA","hijos":[%d]}""".formatted(hijo))))
                .andExpect(status().isCreated());
        String hoy = mvc.perform(con(lucia, get(fam(lucia) + "/asignaciones"))).andReturn().getResponse().getContentAsString();
        long asignacion = JsonPath.<List<Number>>read(hoy, "$[*].id").get(0).longValue();
        mvc.perform(con(lucia, post(fam(lucia) + "/asignaciones/{id}/entregas", asignacion))).andExpect(status().isCreated());

        mvc.perform(con(adulto, get(fam(adulto) + "/avisos").param("desde", desde))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("TAREA_HECHA"))
                .andExpect(jsonPath("$[0].titulo").value("Lucía ha hecho «Poner la mesa»"));
        mvc.perform(con(lucia, get(fam(lucia) + "/avisos").param("desde", desde))).andExpect(jsonPath("$.length()").value(0));

        mvc.perform(con(adulto, json(post(fam(adulto) + "/asignaciones/{id}/revisiones", asignacion),
                "{\"resultado\":\"APROBADA\"}"))).andExpect(status().isCreated());
        mvc.perform(con(lucia, get(fam(lucia) + "/avisos").param("desde", desde)))
                .andExpect(jsonPath("$[0].tipo").value("DINERO"))
                .andExpect(jsonPath("$[0].titulo").value("Te han llegado 10 bellotas"))
                .andExpect(jsonPath("$[0].texto").value("Poner la mesa"));
        // Ya revisada: el adulto no tiene nada pendiente.
        mvc.perform(con(adulto, get(fam(adulto) + "/avisos").param("desde", desde))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(con(adulto, get(fam(adulto) + "/avisos"))).andExpect(status().isBadRequest());
    }
}
