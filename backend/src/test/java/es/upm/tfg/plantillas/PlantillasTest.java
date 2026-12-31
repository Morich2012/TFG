package es.upm.tfg.plantillas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import es.upm.tfg.PruebaIntegracion;

/** «Mis plantillas» de cada familia (V28). */
class PlantillasTest extends PruebaIntegracion {

    private long primera(Sesion s, String tipo) throws Exception {
        return id(mvc.perform(con(s, get(fam(s) + "/plantillas-" + tipo))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    @Test
    void cadaFamiliaCambiaQuitaYAnadeSusPlantillasDeTareasSinTocarLasDeOtras() throws Exception {
        Sesion a = registrarFamilia();
        Sesion b = registrarFamilia();
        long p = primera(a, "tarea");

        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-tarea/{id}", p), "{\"nombre\":\"Hacer la cama bien\",\"precio\":12}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.titulo").value("Hacer la cama bien"))
                .andExpect(jsonPath("$.recompensaSugerida").value(12)).andExpect(jsonPath("$.propia").value(false));
        // Solo cambia el precio: el nombre de antes se queda.
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-tarea/{id}", p), "{\"precio\":15}")))
                .andExpect(jsonPath("$.titulo").value("Hacer la cama bien")).andExpect(jsonPath("$.recompensaSugerida").value(15));
        mvc.perform(con(b, get(fam(b) + "/plantillas-tarea")))
                .andExpect(jsonPath("$[?(@.titulo == 'Hacer la cama bien')]").isEmpty());

        String nueva = mvc.perform(con(a, json(post(fam(a) + "/plantillas-tarea"),
                        "{\"titulo\":\"Pasear a Toby\",\"recompensaSugerida\":8}")))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.propia").value(true)).andExpect(jsonPath("$.grupo").value("mias"))
                .andReturn().getResponse().getContentAsString();
        long propia = id(nueva, "$.id");
        mvc.perform(con(b, get(fam(b) + "/plantillas-tarea"))).andExpect(jsonPath("$[?(@.titulo == 'Pasear a Toby')]").isEmpty());
        // Otra familia no la ve ni la toca, y tampoco puede usar su icono.
        mvc.perform(con(b, json(patch(fam(b) + "/plantillas-tarea/{id}", propia), "{\"precio\":1}")))
                .andExpect(status().isNotFound());
        mvc.perform(con(b, delete(fam(b) + "/plantillas-tarea/{id}", propia))).andExpect(status().isNotFound());

        // Quitar la del catálogo la esconde solo aquí; la propia se borra.
        mvc.perform(con(a, delete(fam(a) + "/plantillas-tarea/{id}", p))).andExpect(status().isNoContent());
        mvc.perform(con(a, get(fam(a) + "/plantillas-tarea"))).andExpect(jsonPath("$[?(@.id == %d)]".formatted(p)).isEmpty());
        mvc.perform(con(b, get(fam(b) + "/plantillas-tarea"))).andExpect(jsonPath("$[?(@.id == %d)]".formatted(p)).isNotEmpty());
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-tarea/{id}", p), "{\"precio\":3}"))).andExpect(status().isNotFound());
        mvc.perform(con(a, delete(fam(a) + "/plantillas-tarea/{id}", propia))).andExpect(status().isNoContent());
        mvc.perform(con(a, get(fam(a) + "/plantillas-tarea"))).andExpect(jsonPath("$[?(@.propia == true)]").isEmpty());

        // Las tareas no tienen euros, y los hijos no tocan las plantillas.
        long otra = primera(a, "tarea");
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-tarea/{id}", otra), "{\"precioEuros\":1}")))
                .andExpect(status().isBadRequest());
        Sesion hijo = vincularHijo(a, altaHijo(a, "Lucía", 2014, null));
        mvc.perform(con(hijo, get(fam(hijo) + "/plantillas-tarea"))).andExpect(status().isForbidden());
    }

    @Test
    void losPremiosPropiosDeDineroRealVanEnEurosYLasBellotasSalenDelCambio() throws Exception {
        Sesion a = registrarFamilia();
        long categoria = id(mvc.perform(con(a, get(fam(a) + "/categorias"))).andReturn().getResponse()
                .getContentAsString(), "$[0].id");

        mvc.perform(con(a, json(post(fam(a) + "/plantillas-recompensa"),
                        "{\"nombre\":\"Ir a la bolera\",\"tipo\":\"ACTIVIDAD\",\"categoriaId\":%d,\"precioSugerido\":90}"
                                .formatted(categoria))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.propia").value(true))
                .andExpect(jsonPath("$.precioSugerido").value(90));
        String dinero = mvc.perform(con(a, json(post(fam(a) + "/plantillas-recompensa"),
                        "{\"nombre\":\"2 € en mano\",\"tipo\":\"DINERO_REAL\",\"categoriaId\":%d,\"precioEuros\":2}"
                                .formatted(categoria))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.precioEuros").value(2))
                .andReturn().getResponse().getContentAsString();
        long euros = id(dinero, "$.id");
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-recompensa/{id}", euros), "{\"precio\":5}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-recompensa/{id}", euros), "{\"precioEuros\":3}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.precioEuros").value(3));
        // Un regalo sin euros, y un dinero real sin euros, no valen.
        mvc.perform(con(a, json(post(fam(a) + "/plantillas-recompensa"),
                        "{\"nombre\":\"Cromos\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precioEuros\":1}".formatted(categoria))))
                .andExpect(status().isBadRequest());
        mvc.perform(con(a, json(post(fam(a) + "/plantillas-recompensa"),
                        "{\"nombre\":\"Paga\",\"tipo\":\"DINERO_REAL\",\"categoriaId\":%d,\"precioSugerido\":10}".formatted(categoria))))
                .andExpect(status().isBadRequest());

        long catalogo = primera(a, "recompensa");
        mvc.perform(con(a, json(patch(fam(a) + "/plantillas-recompensa/{id}", catalogo), "{\"nombre\":\"Helado grande\"}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Helado grande"))
                .andExpect(jsonPath("$.propia").value(false));
        mvc.perform(con(a, delete(fam(a) + "/plantillas-recompensa/{id}", catalogo))).andExpect(status().isNoContent());
        mvc.perform(con(a, get(fam(a) + "/plantillas-recompensa")))
                .andExpect(jsonPath("$[?(@.id == %d)]".formatted(catalogo)).isEmpty());
    }
}
