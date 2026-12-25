package es.upm.tfg.tienda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.PruebaIntegracion;

/** Comparar precios: packs y la comparación del día (V18). */
class CompararPreciosTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private ResultActions comprar(Sesion hijo, long recompensa, long precio, boolean pack) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/compras"),
                "{\"recompensaId\":%d,\"precioEsperado\":%d,\"pack\":%b}".formatted(recompensa, precio, pack))));
    }

    @Test
    void lasOfertasGeneradasNuncaEmpatan() {
        Random azar = new Random(7);
        for (int i = 0; i < 500; i++) {
            long[] o = ServicioComparaciones.generar(azar);
            assertThat(o[1] * o[2]).isNotEqualTo(o[3] * o[0]);
        }
        assertThat(ServicioComparaciones.correcta(1, 3, 5, 12)).isEqualTo("B");
        assertThat(ServicioComparaciones.correcta(1, 2, 5, 12)).isEqualTo("A");
    }

    @Test
    void elPackSeCompraConLaMecanicaYDescuentaSusUnidades() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        long hermano = altaHijo(adulto, "Pablo", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        Sesion pablo = vincularHijo(adulto, hermano);
        ingresar(adulto, hijo, 100);
        ingresar(adulto, hermano, 100);
        long categoria = jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"X\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":3,\"packUnidades\":5}".formatted(categoria))))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"X\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":3,\"packUnidades\":5,\"packPrecio\":12,\"suscripcion\":true}"
                        .formatted(categoria)))).andExpect(status().isBadRequest());
        long cromos = id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Cromo\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":3,\"existencias\":7,\"packUnidades\":5,\"packPrecio\":12}"
                        .formatted(categoria))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.packUnidades").value(5))
                .andReturn().getResponse().getContentAsString(), "$.id");

        // Sin la mecánica no ve el pack ni lo puede comprar.
        mvc.perform(con(pablo, get(fam(pablo) + "/recompensas"))).andExpect(jsonPath("$[0].packUnidades").doesNotExist());
        comprar(pablo, cromos, 12, true).andExpect(status().isForbidden());

        activarMecanica(adulto, hijo, "COMPARAR_PRECIOS");
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas"))).andExpect(jsonPath("$[0].packPrecio").value(12));
        comprar(lucia, cromos, 12, true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.unidades").value(5)).andExpect(jsonPath("$.precioPagado").value(12));
        assertThat(jdbc.sql("SELECT existencias FROM recompensa WHERE id = ?").param(cromos).query(Integer.class).single())
                .isEqualTo(2);
        // Quedan 2: no llega para otro pack.
        comprar(lucia, cromos, 12, true).andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("AGOTADA"));
        // Cancelar el pack repone las 5.
        long compra = jdbc.sql("SELECT id FROM compra WHERE recompensa_id = ?").param(cromos).query(Long.class).single();
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/cancelacion", compra))).andExpect(status().isOk());
        assertThat(jdbc.sql("SELECT existencias FROM recompensa WHERE id = ?").param(cromos).query(Integer.class).single())
                .isEqualTo(7);
    }

    @Test
    void unaComparacionAlDiaQueDaExperienciaSiAcierta() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        mvc.perform(con(lucia, get(fam(lucia) + "/comparaciones/hoy"))).andExpect(status().isForbidden());
        activarMecanica(adulto, hijo, "COMPARAR_PRECIOS");

        String json = mvc.perform(con(lucia, get(fam(lucia) + "/comparaciones/hoy"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.correcta").doesNotExist()).andReturn().getResponse().getContentAsString();
        long id = id(json, "$.id");
        // Pedirla otra vez da la misma.
        mvc.perform(con(lucia, get(fam(lucia) + "/comparaciones/hoy"))).andExpect(jsonPath("$.id").value(id));
        String correcta = ServicioComparaciones.correcta(JsonPath.<Integer>read(json, "$.a.unidades"),
                JsonPath.<Integer>read(json, "$.a.precio"), JsonPath.<Integer>read(json, "$.b.unidades"),
                JsonPath.<Integer>read(json, "$.b.precio"));
        mvc.perform(con(lucia, json(put(fam(lucia) + "/comparaciones/{id}/respuesta", id),
                "{\"respuesta\":\"%s\"}".formatted(correcta)))).andExpect(status().isOk())
                .andExpect(jsonPath("$.acertada").value(true)).andExpect(jsonPath("$.correcta").value(correcta));
        mvc.perform(con(lucia, json(put(fam(lucia) + "/comparaciones/{id}/respuesta", id), "{\"respuesta\":\"A\"}")))
                .andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT puntos FROM evento_experiencia WHERE miembro_id = ? AND motivo = 'COMPARACION_ACERTADA'")
                .param(hijo).query(Integer.class).single()).isEqualTo(10);
    }
}
