package es.upm.tfg.cuestionarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.PruebaIntegracion;

/**
 * Cuestionario de conocimientos inicial y final (RF-44, CU-29): sin respuestas correctas en la
 * API, corrección por área PISA, una vez por momento y el final una semana después del inicial.
 */
class CuestionariosTest extends PruebaIntegracion {

    private static final String HIJOS = "CONOCIMIENTOS_HIJOS";
    private static final String ADULTOS = "CONOCIMIENTOS_ADULTOS";

    @Autowired
    JdbcClient jdbc;

    /** {@code correcta} es null en las de hábito. */
    private record Pregunta(long id, Integer correcta, String area) {
    }

    private List<Pregunta> preguntas(String codigo) {
        return jdbc.sql("""
                SELECT p.id, p.opcion_correcta, p.area_pisa FROM pregunta p JOIN cuestionario c ON c.id = p.cuestionario_id
                 WHERE c.codigo = ? ORDER BY p.orden""")
                .param(codigo).query((rs, i) -> new Pregunta(rs.getLong(1), rs.getObject(2, Integer.class), rs.getString(3)))
                .list();
    }

    /**
     * Respuestas que aciertan todas menos las {@code fallos} primeras; en las de hábito elige siempre
     * la opción {@code habito}.
     */
    private static String cuerpo(String codigo, String momento, List<Pregunta> preguntas, int fallos, int habito) {
        StringJoiner respuestas = new StringJoiner(",");
        for (int i = 0; i < preguntas.size(); i++) {
            Pregunta p = preguntas.get(i);
            int opcion = p.correcta() == null ? habito : i < fallos ? (p.correcta() == 0 ? 1 : 0) : p.correcta();
            respuestas.add("{\"preguntaId\":%d,\"opcion\":%d}".formatted(p.id(), opcion));
        }
        return "{\"cuestionario\":\"%s\",\"momento\":\"%s\",\"respuestas\":[%s]}".formatted(codigo, momento, respuestas);
    }

    private static String cuerpo(String codigo, String momento, List<Pregunta> preguntas, int fallos) {
        return cuerpo(codigo, momento, preguntas, fallos, 0);
    }

    private ResultActions responder(Sesion s, long miembro, String cuerpo) throws Exception {
        return mvc.perform(con(s, json(post(fam(s) + "/miembros/{id}/intentos-cuestionario", miembro), cuerpo)));
    }

    @Test
    void elCuestionarioNoEnsenaLaRespuestaCorrecta() throws Exception {
        Sesion adulto = registrarFamilia();
        Sesion hijo = vincularHijo(adulto, altaHijo(adulto, "Lucía", 2016, "1234"));

        String json = mvc.perform(con(hijo, get("/api/v1/cuestionarios/{codigo}", HIJOS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(HIJOS))
                .andExpect(jsonPath("$.preguntas", hasSize(22)))
                .andExpect(jsonPath("$.preguntas[0].opciones", hasSize(4)))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("correcta");
        List<String> areas = JsonPath.read(json, "$.preguntas[?(@.tipo == 'CONOCIMIENTO')].areaPisa");
        assertThat(areas).hasSize(16).containsOnly("DT", "PG", "RR", "PF");
        assertThat(JsonPath.<List<String>>read(json, "$.preguntas[?(@.tipo == 'HABITO')].id")).hasSize(6);

        mvc.perform(con(adulto, get("/api/v1/cuestionarios/{codigo}", ADULTOS)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.preguntas", hasSize(16)));
        mvc.perform(con(adulto, get("/api/v1/cuestionarios/{codigo}", "NO_EXISTE")))
                .andExpect(status().isNotFound());
    }

    @Test
    void corrigePorAreaYSoloUnaVezPorMomento() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijoId = altaHijo(adulto, "Lucía", 2016, "1234");
        Sesion hijo = vincularHijo(adulto, hijoId);
        List<Pregunta> preguntas = preguntas(HIJOS);
        String inicial = cuerpo(HIJOS, "INICIAL", preguntas, 2, 1);

        String resultado = responder(hijo, hijoId, inicial)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.miembroId").value(hijoId))
                .andExpect(jsonPath("$.momento").value("INICIAL"))
                .andExpect(jsonPath("$.aciertos").value(14))
                .andExpect(jsonPath("$.total").value(16))
                // Seis hábitos de 0 a 3, todos con la opción 1.
                .andExpect(jsonPath("$.habitos.puntos").value(6))
                .andExpect(jsonPath("$.habitos.maximo").value(18))
                .andReturn().getResponse().getContentAsString();
        // Las dos primeras preguntas, las que falla, son de dinero y transacciones.
        assertThat(preguntas.get(0).area()).isEqualTo("DT");
        assertThat(preguntas.get(1).area()).isEqualTo("DT");
        assertThat((Integer) JsonPath.read(resultado, "$.porArea.DT.aciertos")).isEqualTo(2);
        assertThat((Integer) JsonPath.read(resultado, "$.porArea.DT.total")).isEqualTo(4);
        assertThat((Integer) JsonPath.read(resultado, "$.porArea.PG.aciertos")).isEqualTo(4);

        responder(hijo, hijoId, inicial)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("YA_RESPONDIDO"));

        // El final, antes de una semana, todavía no.
        responder(hijo, hijoId, cuerpo(HIJOS, "FINAL", preguntas, 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        jdbc.sql("UPDATE intento_cuestionario SET respondido_en = respondido_en - interval '8 days' WHERE miembro_id = ?")
                .param(hijoId).update();
        responder(hijo, hijoId, cuerpo(HIJOS, "FINAL", preguntas, 0, 3))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aciertos").value(16))
                .andExpect(jsonPath("$.habitos.puntos").value(18));

        // El hijo ve sus dos intentos, el inicial primero; los adultos, los de toda la familia.
        mvc.perform(con(hijo, get(fam(hijo) + "/resultados-cuestionarios")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].momento").value("INICIAL"))
                .andExpect(jsonPath("$[0].porArea.DT.aciertos").value(2))
                .andExpect(jsonPath("$[0].habitos.puntos").value(6))
                .andExpect(jsonPath("$[1].momento").value("FINAL"))
                .andExpect(jsonPath("$[1].porArea.DT.aciertos").value(4))
                .andExpect(jsonPath("$[1].habitos.puntos").value(18));
        responder(adulto, adulto.miembroId(), cuerpo(ADULTOS, "INICIAL", preguntas(ADULTOS), 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aciertos").value(7))
                .andExpect(jsonPath("$.total").value(7))
                .andExpect(jsonPath("$.habitos.maximo").value(27));
        mvc.perform(con(adulto, get(fam(adulto) + "/resultados-cuestionarios")))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(con(hijo, get(fam(hijo) + "/resultados-cuestionarios")))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void rechazaRespuestasIncompletasOAjenas() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijoId = altaHijo(adulto, "Lucía", 2016, "1234");
        Sesion hijo = vincularHijo(adulto, hijoId);
        List<Pregunta> preguntas = preguntas(HIJOS);

        // Falta una pregunta.
        responder(hijo, hijoId, cuerpo(HIJOS, "INICIAL", preguntas.subList(1, preguntas.size()), 0))
                .andExpect(status().isBadRequest());
        // Una pregunta repetida.
        List<Pregunta> repetida = new ArrayList<>(preguntas);
        repetida.add(preguntas.get(0));
        responder(hijo, hijoId, cuerpo(HIJOS, "INICIAL", repetida, 0)).andExpect(status().isBadRequest());
        // Una opción que no existe.
        String fuera = cuerpo(HIJOS, "INICIAL", preguntas, 0)
                .replace("{\"preguntaId\":%d,\"opcion\":%d}".formatted(preguntas.get(0).id(), preguntas.get(0).correcta()),
                        "{\"preguntaId\":%d,\"opcion\":9}".formatted(preguntas.get(0).id()));
        responder(hijo, hijoId, fuera).andExpect(status().isBadRequest());
        // Una pregunta del cuestionario de adultos.
        List<Pregunta> mezcla = new ArrayList<>(preguntas);
        mezcla.add(preguntas(ADULTOS).get(0));
        responder(hijo, hijoId, cuerpo(HIJOS, "INICIAL", mezcla, 0)).andExpect(status().isBadRequest());
        // El cuestionario de adultos no es para un hijo.
        responder(hijo, hijoId, cuerpo(ADULTOS, "INICIAL", preguntas(ADULTOS), 0)).andExpect(status().isBadRequest());
        // El final sin el inicial.
        responder(hijo, hijoId, cuerpo(HIJOS, "FINAL", preguntas, 0))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        // Nadie responde por otro: ni el adulto por el hijo ni el hijo por el adulto.
        responder(adulto, hijoId, cuerpo(HIJOS, "INICIAL", preguntas, 0)).andExpect(status().isForbidden());
        responder(hijo, adulto.miembroId(), cuerpo(ADULTOS, "INICIAL", preguntas(ADULTOS), 0))
                .andExpect(status().isNotFound());

        assertThat(jdbc.sql("SELECT count(*) FROM intento_cuestionario WHERE miembro_id = ?").param(hijoId)
                .query(Long.class).single()).isZero();
    }
}
