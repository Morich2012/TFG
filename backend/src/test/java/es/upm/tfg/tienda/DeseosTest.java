package es.upm.tfg.tienda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** Lista de deseos con espera (V13). */
class DeseosTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private long patines(Sesion adulto) throws Exception {
        long categoria = jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
        return id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Patines\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":40}".formatted(categoria))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions apuntar(Sesion hijo, long recompensa) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/deseos"), "{\"recompensaId\":%d}".formatted(recompensa))));
    }

    private ResultActions comprar(Sesion hijo, long recompensa) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/compras"), "{\"recompensaId\":%d}".formatted(recompensa))));
    }

    /** Hace como si el deseo se hubiera apuntado hace días: la espera ya ha pasado. */
    private void pasarLaEspera(long deseo) {
        jdbc.sql("UPDATE deseo SET creado_en = now() - interval '3 days', disponible_en = now() - interval '1 hour' WHERE id = ?")
                .param(deseo).update();
    }

    private long logros(long hijo, String codigo) {
        return jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = ?")
                .params(hijo, codigo).query(Long.class).single();
    }

    @Test
    void loApuntadoNoSeCompraHastaQuePasaLaEspera() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2014, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long patines = patines(adulto);
        ingresar(adulto, hijo, 100);

        apuntar(lucia, patines).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, hijo, "LISTA_DESEOS");

        // La familia decide la espera: 3 días.
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"diasEsperaDeseos\":3}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.diasEsperaDeseos").value(3));
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"diasEsperaDeseos\":8}"))).andExpect(status().isBadRequest());

        long deseo = id(apuntar(lucia, patines).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreRecompensa").value("Patines"))
                .andExpect(jsonPath("$.precioApuntado").value(40))
                .andExpect(jsonPath("$.disponible").value(false))
                .andExpect(jsonPath("$.estado").value("ESPERANDO"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        assertThat(jdbc.sql("SELECT extract(epoch FROM disponible_en - creado_en) / 86400 FROM deseo WHERE id = ?")
                .param(deseo).query(Double.class).single()).isEqualTo(3.0);
        apuntar(lucia, patines).andExpect(status().isConflict());

        // Mientras espera, no se puede comprar.
        comprar(lucia, patines).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("lista de deseos")));

        pasarLaEspera(deseo);
        mvc.perform(con(lucia, get(fam(lucia) + "/deseos"))).andExpect(jsonPath("$[0].disponible").value(true));
        long compra = id(comprar(lucia, patines).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(con(adulto, get(fam(adulto) + "/deseos?estado=COMPRADO&hijoId=" + hijo)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].compraId").value(compra));
        mvc.perform(con(lucia, get(fam(lucia) + "/deseos"))).andExpect(jsonPath("$", hasSize(0)));
        // Comprar lo que no está en la lista sigue igual.
        comprar(lucia, patines).andExpect(status().isCreated());
    }

    @Test
    void quitarloTrasEsperarEsLoQueSePremia() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Pablo", 2014, null);
        activarMecanica(adulto, hijo, "LISTA_DESEOS");
        Sesion pablo = vincularHijo(adulto, hijo);
        long patines = patines(adulto);

        // Quitarlo enseguida no da el logro.
        long primero = id(apuntar(pablo, patines).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(pablo, delete(fam(pablo) + "/deseos/{id}", primero))).andExpect(status().isNoContent());
        assertThat(logros(hijo, "DESEO_PENSADO")).isZero();
        mvc.perform(con(pablo, delete(fam(pablo) + "/deseos/{id}", primero))).andExpect(status().isConflict());

        long segundo = id(apuntar(pablo, patines).andReturn().getResponse().getContentAsString(), "$.id");
        pasarLaEspera(segundo);
        mvc.perform(con(pablo, delete(fam(pablo) + "/deseos/{id}", segundo))).andExpect(status().isNoContent());
        assertThat(logros(hijo, "DESEO_PENSADO")).isEqualTo(1);
        mvc.perform(con(pablo, get(fam(pablo) + "/deseos?estado=DESCARTADO"))).andExpect(jsonPath("$", hasSize(2)));

        // Un adulto no apunta ni quita deseos.
        apuntar(adulto, patines).andExpect(status().isForbidden());
    }
}
