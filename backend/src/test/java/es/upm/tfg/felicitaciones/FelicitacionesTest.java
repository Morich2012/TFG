package es.upm.tfg.felicitaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/**
 * Felicitaciones: el adulto escribe, el hijo lee las suyas y las marca como leídas; validación del
 * texto, privacidad entre hermanos, borrado con la baja y al cumplir un año.
 */
class FelicitacionesTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioFelicitaciones felicitaciones;

    private ResultActions felicitar(Sesion s, long hijo, String texto) throws Exception {
        return mvc.perform(con(s, json(post(fam(s) + "/miembros/{id}/felicitaciones", hijo),
                "{\"texto\":\"%s\"}".formatted(texto))));
    }

    private ResultActions listar(Sesion s, long hijo, String consulta) throws Exception {
        return mvc.perform(con(s, get(fam(s) + "/miembros/{id}/felicitaciones" + consulta, hijo)));
    }

    @Test
    void elAdultoFelicitaYElHijoLaLeeUnaSolaVez() throws Exception {
        Sesion mama = registrarFamilia();
        long lucia = altaHijo(mama, "Lucía", 2016, null);
        Sesion sLucia = vincularHijo(mama, lucia);

        String res = felicitar(mama, lucia, "  ¡Qué orgullo! Has llenado tu hucha.  ")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", Matchers.containsString("/felicitaciones/")))
                .andExpect(jsonPath("$.texto").value("¡Qué orgullo! Has llenado tu hucha."))
                .andExpect(jsonPath("$.autorNombre").value("Mamá"))
                .andExpect(jsonPath("$.leidaEn").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = id(res, "$.id");

        listar(sLucia, lucia, "?sinLeer=true").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        String leida = mvc.perform(con(sLucia, put(fam(sLucia) + "/felicitaciones/{id}/lectura", id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leidaEn").exists())
                .andReturn().getResponse().getContentAsString();
        // Leerla otra vez conserva la primera fecha.
        String otraVez = mvc.perform(con(sLucia, put(fam(sLucia) + "/felicitaciones/{id}/lectura", id)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(OffsetDateTime.parse(com.jayway.jsonpath.JsonPath.read(otraVez, "$.leidaEn")).toInstant())
                .isEqualTo(OffsetDateTime.parse(com.jayway.jsonpath.JsonPath.read(leida, "$.leidaEn")).toInstant());

        listar(sLucia, lucia, "?sinLeer=true").andExpect(jsonPath("$.length()").value(0));
        listar(sLucia, lucia, "").andExpect(jsonPath("$.length()").value(1));
        listar(mama, lucia, "").andExpect(jsonPath("$[0].leidaEn").exists());
    }

    @Test
    void laFelicitacionGuardaSuMotivoSiLoHay() throws Exception {
        Sesion mama = registrarFamilia();
        long lucia = altaHijo(mama, "Lucía", 2016, null);
        Sesion sLucia = vincularHijo(mama, lucia);

        mvc.perform(con(mama, json(post(fam(mama) + "/miembros/{id}/felicitaciones", lucia),
                        "{\"texto\":\"¡Qué orgullo!\",\"motivo\":\"  Has llenado tu hucha «Bici»  \"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").value("Has llenado tu hucha «Bici»"));
        felicitar(mama, lucia, "¡Sigue así!").andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").doesNotExist());
        mvc.perform(con(mama, json(post(fam(mama) + "/miembros/{id}/felicitaciones", lucia),
                        "{\"texto\":\"¡Bien!\",\"motivo\":\"   \"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").doesNotExist());
        mvc.perform(con(mama, json(post(fam(mama) + "/miembros/{id}/felicitaciones", lucia),
                        "{\"texto\":\"¡Bien!\",\"motivo\":\"%s\"}".formatted("a".repeat(141)))))
                .andExpect(status().isBadRequest());

        listar(sLucia, lucia, "").andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].motivo").value("Has llenado tu hucha «Bici»"));
    }

    @Test
    void textoValidadoYSoloParaHijos() throws Exception {
        Sesion mama = registrarFamilia();
        long lucia = altaHijo(mama, "Lucía", 2016, null);
        felicitar(mama, lucia, "   ").andExpect(status().isBadRequest());
        felicitar(mama, lucia, "a".repeat(141)).andExpect(status().isBadRequest());
        felicitar(mama, lucia, "a".repeat(140)).andExpect(status().isCreated());
        felicitar(mama, mama.miembroId(), "¡Bien!").andExpect(status().isBadRequest());
        felicitar(mama, 999_999, "¡Bien!").andExpect(status().isNotFound());
    }

    @Test
    void unHijoNoFelicitaNiVeLasDeSuHermanoNiLasLee() throws Exception {
        Sesion mama = registrarFamilia();
        long lucia = altaHijo(mama, "Lucía", 2016, null);
        long pablo = altaHijo(mama, "Pablo", 2018, null);
        Sesion sLucia = vincularHijo(mama, lucia);
        long dePablo = id(felicitar(mama, pablo, "¡Sigue así!").andReturn().getResponse().getContentAsString(), "$.id");

        felicitar(sLucia, pablo, "¡Bien!").andExpect(status().isForbidden());
        listar(sLucia, pablo, "").andExpect(status().isNotFound());
        mvc.perform(con(sLucia, put(fam(sLucia) + "/felicitaciones/{id}/lectura", dePablo)))
                .andExpect(status().isNotFound());
        mvc.perform(con(mama, put(fam(mama) + "/felicitaciones/{id}/lectura", dePablo)))
                .andExpect(status().isForbidden());

        // Otra familia no la ve.
        Sesion otra = registrarFamilia();
        mvc.perform(con(otra, get(fam(mama) + "/miembros/{id}/felicitaciones", pablo)))
                .andExpect(status().isNotFound());
    }

    @Test
    void seBorranConLaBajaYAlCumplirUnAnio() throws Exception {
        Sesion mama = registrarFamilia();
        long lucia = altaHijo(mama, "Lucía", 2016, null);
        long pablo = altaHijo(mama, "Pablo", 2018, null);
        felicitar(mama, lucia, "¡Qué orgullo!").andExpect(status().isCreated());
        long antigua = id(felicitar(mama, lucia, "Del curso pasado").andReturn().getResponse().getContentAsString(),
                "$.id");
        felicitar(mama, pablo, "¡A por la siguiente meta!").andExpect(status().isCreated());

        jdbc.sql("UPDATE felicitacion SET creada_en = now() - interval '1 year 1 day' WHERE id = ?")
                .param(antigua).update();
        // Ya no sale en la lista aunque aún no se haya borrado.
        listar(mama, lucia, "").andExpect(jsonPath("$.length()").value(1));
        assertThat(felicitaciones.borrarAntiguas()).isGreaterThanOrEqualTo(1);
        assertThat(cuantas(lucia)).isEqualTo(1);

        mvc.perform(con(mama, delete(fam(mama) + "/miembros/{id}", pablo))).andExpect(status().isNoContent());
        assertThat(cuantas(pablo)).isZero();
        assertThat(cuantas(lucia)).isEqualTo(1);
    }

    private long cuantas(long hijo) {
        return jdbc.sql("SELECT count(*) FROM felicitacion WHERE hijo_id = ?").param(hijo).query(Long.class).single();
    }
}
