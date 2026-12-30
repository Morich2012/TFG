package es.upm.tfg.aprende;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** Aprende: catálogo de vídeos, preguntas, recomendaciones y tareas de ver un vídeo (V21). */
class AprendeTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private long video(String youtubeId) {
        return jdbc.sql("SELECT id FROM video WHERE familia_id IS NULL AND youtube_id = ?").param(youtubeId)
                .query(Long.class).single();
    }

    private String correcta(long video) {
        return jdbc.sql("SELECT respuesta_correcta FROM video WHERE id = ?").param(video).query(String.class).single();
    }

    @Test
    void reconoceLosEnlacesDeYoutube() {
        assertThat(ServicioVideos.youtubeId("https://www.youtube.com/watch?v=187yOH-TtDQ")).isEqualTo("187yOH-TtDQ");
        assertThat(ServicioVideos.youtubeId("https://youtube.com/watch?pp=x&v=187yOH-TtDQ&t=3")).isEqualTo("187yOH-TtDQ");
        assertThat(ServicioVideos.youtubeId("https://youtu.be/187yOH-TtDQ?si=abc")).isEqualTo("187yOH-TtDQ");
        assertThat(ServicioVideos.youtubeId("https://www.youtube.com/shorts/Qu0bMfzkAW0")).isEqualTo("Qu0bMfzkAW0");
        assertThat(ServicioVideos.youtubeId("m.youtube.com/embed/-4Wh6iUb91I")).isEqualTo("-4Wh6iUb91I");
        assertThat(ServicioVideos.youtubeId("187yOH-TtDQ")).isEqualTo("187yOH-TtDQ");
        assertThat(ServicioVideos.youtubeId("https://vimeo.com/123456789")).isNull();
        assertThat(ServicioVideos.youtubeId("https://www.youtube.com/watch?v=corto")).isNull();
    }

    @Test
    void losRetiradosDelCatalogoSoloSalenSiHayUnaTareaDeVerlos() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        long golosina = video("Zqv6yfADo_c"); // retirado en V26
        List<String> youtube = JsonPath.read(mvc.perform(con(adulto, get(fam(adulto) + "/videos")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[*].youtubeId");
        assertThat(youtube).contains("7o-Fjt1kJ_U", "vs2imuuY414").doesNotContain("Zqv6yfADo_c", "zN-jBd_lL7M");

        mvc.perform(con(adulto, json(post(fam(adulto) + "/tareas"),
                "{\"titulo\":\"Ver el vídeo\",\"recompensa\":5,\"periodicidad\":\"UNICA\",\"hijos\":[%d],\"videoId\":%d}"
                        .formatted(hijo, golosina))))
                .andExpect(status().isCreated());
        youtube = JsonPath.read(mvc.perform(con(adulto, get(fam(adulto) + "/videos"))).andReturn().getResponse()
                .getContentAsString(), "$[*].youtubeId");
        assertThat(youtube).contains("Zqv6yfADo_c");
    }

    @Test
    void elHijoVeLosDeSusMecanicasYLosRecomendadosPeroNoLosOcultos() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long trabajo = video("8WS0JyhJ5Gc");    // TAREAS: desbloqueada desde el principio
        long inflacion = video("7o-Fjt1kJ_U");  // INFLACION: bloqueada

        String suyos = mvc.perform(con(lucia, get(fam(lucia) + "/videos"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(suyos, "$[*].id");
        assertThat(ids).contains((int) trabajo).doesNotContain((int) inflacion);
        assertThat(suyos).doesNotContain("respuestaCorrecta");
        mvc.perform(con(lucia, get(fam(lucia) + "/videos"))).andExpect(jsonPath("$[0].pregunta.respuestas.length()").value(3));

        // Recomendado: lo ve, y el primero, aunque no tenga la mecánica.
        mvc.perform(con(adulto, put(fam(adulto) + "/videos/{v}/recomendaciones/{h}", inflacion, hijo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recomendado").value(true));
        mvc.perform(con(lucia, get(fam(lucia) + "/videos"))).andExpect(jsonPath("$[0].id").value(inflacion));
        // El hijo no puede recomendar ni ocultar.
        mvc.perform(con(lucia, put(fam(lucia) + "/videos/{v}/recomendaciones/{h}", trabajo, hijo)))
                .andExpect(status().isForbidden());

        // Oculto: desaparece para el hijo, aunque esté recomendado; el adulto lo sigue viendo.
        mvc.perform(con(adulto, json(put(fam(adulto) + "/videos/{v}/oculto", inflacion), "{\"oculto\":true}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.oculto").value(true));
        ids = JsonPath.read(mvc.perform(con(lucia, get(fam(lucia) + "/videos"))).andReturn().getResponse()
                .getContentAsString(), "$[*].id");
        assertThat(ids).doesNotContain((int) inflacion);
        mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", inflacion), "{}")))
                .andExpect(status().isNotFound());
        ids = JsonPath.read(mvc.perform(con(adulto, get(fam(adulto) + "/videos"))).andReturn().getResponse()
                .getContentAsString(), "$[*].id");
        assertThat(ids).contains((int) inflacion);
        // Los del catálogo no se borran.
        mvc.perform(con(adulto, delete(fam(adulto) + "/videos/{v}", inflacion))).andExpect(status().isConflict());
    }

    @Test
    void acertarLaPreguntaDaExperienciaUnaVezYEntregaSuTarea() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long trabajo = video("8WS0JyhJ5Gc");
        mvc.perform(con(adulto, json(post(fam(adulto) + "/tareas"),
                "{\"titulo\":\"Ver el vídeo del trabajo\",\"recompensa\":5,\"periodicidad\":\"UNICA\",\"hijos\":[%d],\"videoId\":%d}"
                        .formatted(hijo, trabajo))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.videoId").value(trabajo));
        long asignacion = id(mvc.perform(con(lucia, get(fam(lucia) + "/asignaciones")))
                .andExpect(jsonPath("$[0].videoId").value(trabajo)).andReturn().getResponse().getContentAsString(),
                "$[0].id");
        // No se entrega a mano.
        mvc.perform(con(lucia, post(fam(lucia) + "/asignaciones/{id}/entregas", asignacion)))
                .andExpect(status().isConflict());

        // Solo verlo, sin responder: queda visto, sin puntos ni entrega.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", trabajo), "{}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.acertada").value(false))
                .andExpect(jsonPath("$.puntos").value(0));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", trabajo),
                "{\"respuesta\":\"Solo para no aburrirse\"}")))
                .andExpect(jsonPath("$.acertada").value(false)).andExpect(jsonPath("$.intentos").value(1));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", trabajo),
                "{\"respuesta\":\"%s\"}".formatted(correcta(trabajo)))))
                .andExpect(jsonPath("$.acertada").value(true)).andExpect(jsonPath("$.puntos").value(10))
                .andExpect(jsonPath("$.tareasEntregadas").value(1)).andExpect(jsonPath("$.intentos").value(2));
        // Repetir el acierto no da más puntos.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", trabajo),
                "{\"respuesta\":\"%s\"}".formatted(correcta(trabajo))))).andExpect(jsonPath("$.puntos").value(0));
        assertThat(jdbc.sql("SELECT estado FROM asignacion_tarea WHERE id = ?").param(asignacion)
                .query(String.class).single()).isEqualTo("HECHA");
        mvc.perform(con(lucia, get(fam(lucia) + "/videos"))).andExpect(jsonPath("$[0].acertado").value(true));
    }

    @Test
    void cincoVideosAcertadosDanElLogroYElAdultoAnadeLosSuyos() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        // Enlace que no es de YouTube y pregunta a medias: no.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/videos"),
                "{\"mecanica\":\"TAREAS\",\"enlace\":\"https://vimeo.com/1\",\"titulo\":\"X\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, json(post(fam(adulto) + "/videos"),
                "{\"mecanica\":\"TAREAS\",\"enlace\":\"https://youtu.be/aaaaaaaaaaa\",\"titulo\":\"X\",\"pregunta\":\"¿?\"}")))
                .andExpect(status().isBadRequest());
        long[] propios = new long[5];
        for (int i = 0; i < 5; i++) {
            String json = mvc.perform(con(adulto, json(post(fam(adulto) + "/videos"), """
                    {"mecanica":"TAREAS","enlace":"https://youtu.be/vid%08d","titulo":"Vídeo %d","pregunta":"¿Cuánto es 2 + 2?",
                     "respuestaCorrecta":"4","respuestasIncorrectas":["3","5"]}""".formatted(i, i))))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.propio").value(true))
                    .andExpect(jsonPath("$.pregunta.respuestas[0]").value("3"))
                    .andReturn().getResponse().getContentAsString();
            propios[i] = id(json, "$.id");
        }
        mvc.perform(con(adulto, json(post(fam(adulto) + "/videos"),
                "{\"mecanica\":\"TAREAS\",\"enlace\":\"https://youtu.be/vid00000000\",\"titulo\":\"Repetido\"}")))
                .andExpect(status().isConflict());
        for (long v : propios) {
            mvc.perform(con(lucia, json(post(fam(lucia) + "/videos/{v}/visualizaciones", v), "{\"respuesta\":\"4\"}")))
                    .andExpect(jsonPath("$.acertada").value(true));
        }
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'MENTE_CURIOSA'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);
        // Los suyos sí se borran.
        mvc.perform(con(adulto, delete(fam(adulto) + "/videos/{v}", propios[0]))).andExpect(status().isNoContent());
        // Otra familia no ve los de esta.
        Sesion otra = registrarFamilia();
        mvc.perform(con(otra, json(put(fam(otra) + "/videos/{v}/oculto", propios[1]), "{\"oculto\":true}")))
                .andExpect(status().isNotFound());
    }
}
