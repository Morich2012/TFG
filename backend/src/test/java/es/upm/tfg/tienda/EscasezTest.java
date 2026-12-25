package es.upm.tfg.tienda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Oferta y demanda: lo escaso cuesta más (V17). */
class EscasezTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private ResultActions comprar(Sesion hijo, long recompensa, long precio) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/compras"),
                "{\"recompensaId\":%d,\"precioEsperado\":%d}".formatted(recompensa, precio))));
    }

    @Test
    void elRecargoSoloAplicaSiQuedanPocas() {
        assertThat(Escasez.precio(10, null)).isEqualTo(10);
        assertThat(Escasez.precio(10, 3)).isEqualTo(10);
        assertThat(Escasez.precio(10, 2)).isEqualTo(12);
        assertThat(Escasez.precio(11, 1)).isEqualTo(14);
        assertThat(Escasez.precio(10, 0)).isEqualTo(10);
    }

    @Test
    void conPocasExistenciasCuestaUnVeintePorCientoMasSoloSiTieneLaMecanica() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        long hermano = altaHijo(adulto, "Pablo", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        Sesion pablo = vincularHijo(adulto, hermano);
        activarMecanica(adulto, hijo, "OFERTA_DEMANDA");
        ingresar(adulto, hijo, 100);
        ingresar(adulto, hermano, 100);
        long categoria = jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
        long cine = id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Entrada de cine\",\"tipo\":\"ACTIVIDAD\",\"categoriaId\":%d,\"precio\":10,\"existencias\":3}"
                        .formatted(categoria)))).andReturn().getResponse().getContentAsString(), "$.id");

        // Quedan 3: precio normal. Tras una compra quedan 2: 12 para Lucía, 10 para Pablo (sin la mecánica).
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas"))).andExpect(jsonPath("$[0].precio").value(10))
                .andExpect(jsonPath("$[0].escasez").value(false));
        comprar(lucia, cine, 10).andExpect(status().isCreated());
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas"))).andExpect(jsonPath("$[0].precio").value(12))
                .andExpect(jsonPath("$[0].precioBase").value(10)).andExpect(jsonPath("$[0].escasez").value(true));
        mvc.perform(con(pablo, get(fam(pablo) + "/recompensas"))).andExpect(jsonPath("$[0].precio").value(10));
        mvc.perform(con(adulto, get(fam(adulto) + "/recompensas"))).andExpect(jsonPath("$[0].precio").value(10));
        comprar(lucia, cine, 10).andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("PRECIO_CAMBIADO"));
        comprar(lucia, cine, 12).andExpect(status().isCreated()).andExpect(jsonPath("$.precioPagado").value(12));
        comprar(pablo, cine, 10).andExpect(status().isCreated()).andExpect(jsonPath("$.precioPagado").value(10));
        comprar(lucia, cine, 12).andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("AGOTADA"));

        // Reponer devuelve el precio de base.
        mvc.perform(con(adulto, json(patch(fam(adulto) + "/recompensas/{id}", cine), "{\"existencias\":5}")))
                .andExpect(status().isOk());
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas"))).andExpect(jsonPath("$[0].precio").value(10));
    }
}
