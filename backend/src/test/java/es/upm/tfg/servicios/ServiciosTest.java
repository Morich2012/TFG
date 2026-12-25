package es.upm.tfg.servicios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Mis servicios: el hijo ofrece y pone precio, el adulto contrata y paga (V16). */
class ServiciosTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private ResultActions estado(Sesion s, long contrato, String estado) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/contratos/{id}/estado", contrato), "{\"estado\":\"%s\"}".formatted(estado))));
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void elHijoOfreceElAdultoContrataYPagaCuandoEstaHecho() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        long hermano = altaHijo(adulto, "Pablo", 2014, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        Sesion pablo = vincularHijo(adulto, hermano);
        String coche = "{\"nombre\":\"Lavar el coche\",\"descripcion\":\"Por dentro y por fuera\",\"precio\":15}";

        mvc.perform(con(lucia, json(post(fam(lucia) + "/servicios"), coche))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, hijo, "SERVICIOS");
        mvc.perform(con(lucia, json(post(fam(lucia) + "/servicios"), "{\"nombre\":\"Caro\",\"precio\":5000}")))
                .andExpect(status().isBadRequest());
        long servicio = id(mvc.perform(con(lucia, json(post(fam(lucia) + "/servicios"), coche)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.precio").value(15))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(adulto, json(post(fam(adulto) + "/servicios/{id}/contratos", servicio), "{}")))
                .andExpect(status().isCreated());
        long contrato = id(mvc.perform(con(adulto, get(fam(adulto) + "/contratos")))
                .andExpect(jsonPath("$[0].estado").value("CONTRATADO"))
                .andExpect(jsonPath("$[0].nombreServicio").value("Lavar el coche"))
                .andReturn().getResponse().getContentAsString(), "$[0].id");

        // Otro hijo no lo ve ni lo toca; el adulto no puede pagar lo que no está hecho.
        mvc.perform(con(pablo, get(fam(pablo) + "/contratos"))).andExpect(jsonPath("$.length()").value(0));
        estado(pablo, contrato, "HECHO").andExpect(status().isNotFound());
        estado(adulto, contrato, "PAGADO").andExpect(status().isConflict());
        estado(adulto, contrato, "HECHO").andExpect(status().isForbidden());
        estado(lucia, contrato, "PAGADO").andExpect(status().isForbidden());

        estado(lucia, contrato, "HECHO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("HECHO"));
        estado(adulto, contrato, "PAGADO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PAGADO"));
        estado(adulto, contrato, "CANCELADO").andExpect(status().isConflict());
        assertThat(monedero(hijo)).isEqualTo(15);
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE tipo = 'SERVICIO' AND familia_id = ?")
                .param(adulto.familiaId()).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'PRIMER_SERVICIO'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);
        mvc.perform(con(lucia, get(fam(lucia) + "/servicios"))).andExpect(jsonPath("$[0].vecesPagado").value(1));

        // Lo contratado se respeta aunque lo retire; después ya no se puede contratar.
        long otro = id(mvc.perform(con(adulto, post(fam(adulto) + "/servicios/{id}/contratos", servicio)))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(pablo, delete(fam(pablo) + "/servicios/{id}", servicio))).andExpect(status().isNotFound());
        mvc.perform(con(lucia, delete(fam(lucia) + "/servicios/{id}", servicio))).andExpect(status().isNoContent());
        mvc.perform(con(adulto, post(fam(adulto) + "/servicios/{id}/contratos", servicio))).andExpect(status().isConflict());
        mvc.perform(con(adulto, get(fam(adulto) + "/servicios"))).andExpect(jsonPath("$.length()").value(0));
        estado(adulto, otro, "CANCELADO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));
        assertThat(monedero(hijo)).isEqualTo(15);
    }
}
