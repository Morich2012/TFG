package es.upm.tfg.estadisticas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/** Estadísticas de un hijo de punta a punta (RF-26) y quién puede verlas. */
class EstadisticasTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Test
    void resumeLoQueHaGanadoGastadoYAhorrado() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META");
        ingresar(adulto, hijo, 100);
        long chuches = jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
        long helado = id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Helado\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":20}".formatted(chuches))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(lucia, json(post(fam(lucia) + "/compras"), "{\"recompensaId\":%d}".formatted(helado))))
                .andExpect(status().isCreated());
        long hucha = id(mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":500}")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas/{id}/aportaciones", hucha), "{\"cantidad\":30}")))
                .andExpect(status().isCreated());

        LocalDate lunes = LocalDate.now(ZoneId.of("Europe/Madrid")).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/estadisticas", hijo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agrupacion").value("SEMANA"))
                .andExpect(jsonPath("$.desde").value(lunes.minusWeeks(11).toString()))
                .andExpect(jsonPath("$.serieSaldo.length()").value(12))
                .andExpect(jsonPath("$.serieSaldo[0].monedero").value(0))
                .andExpect(jsonPath("$.serieSaldo[11].periodo").value(lunes.toString()))
                .andExpect(jsonPath("$.serieSaldo[11].monedero").value(50))
                .andExpect(jsonPath("$.serieSaldo[11].huchas").value(30))
                .andExpect(jsonPath("$.ingresosPorTipo.AJUSTE_MANUAL").value(100))
                .andExpect(jsonPath("$.gastosPorCategoria[0].categoria.nombre").value("Chuches y caprichos"))
                .andExpect(jsonPath("$.gastosPorCategoria[0].total").value(20))
                .andExpect(jsonPath("$.gastosPorCategoria[0].origen").doesNotExist())
                .andExpect(jsonPath("$.gastosPorCategoria.length()").value(1))
                .andExpect(jsonPath("$.interesGenerado").value(0))
                .andExpect(jsonPath("$.tasaAhorro").value(0.8));
        // Por días, solo hoy: lo mismo en un punto.
        String hoy = LocalDate.now(ZoneId.of("Europe/Madrid")).toString();
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", hijo)
                        .param("agrupacion", "DIA").param("desde", hoy).param("hasta", hoy)))
                .andExpect(jsonPath("$.serieSaldo.length()").value(1))
                .andExpect(jsonPath("$.serieSaldo[0].monedero").value(50));
    }

    @Test
    void loQueSaleSinCategoriaVaPorSuOrigen() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        ingresar(adulto, hijo, 100);
        ingresar(adulto, hijo, -30);

        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", hijo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gastosPorCategoria.length()").value(1))
                .andExpect(jsonPath("$.gastosPorCategoria[0].categoria").doesNotExist())
                .andExpect(jsonPath("$.gastosPorCategoria[0].origen").value("AJUSTE_MANUAL"))
                .andExpect(jsonPath("$.gastosPorCategoria[0].total").value(30));
    }

    @Test
    void soloLasVeElPropioHijoOUnAdultoYConUnIntervaloRazonable() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2016, null);
        long pablo = altaHijo(adulto, "Pablo", 2018, null);
        Sesion sesionLucia = vincularHijo(adulto, lucia);

        mvc.perform(con(sesionLucia, get(fam(sesionLucia) + "/miembros/{id}/estadisticas", pablo)))
                .andExpect(status().isNotFound());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", adulto.miembroId())))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", pablo)
                        .param("desde", "2026-12-10").param("hasta", "2026-12-01")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", pablo)
                        .param("agrupacion", "DIA").param("desde", "2024-01-01").param("hasta", "2026-12-01")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/estadisticas", pablo)
                        .param("agrupacion", "MES").param("desde", "2024-01-01").param("hasta", "2026-12-01")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serieSaldo.length()").value(36));
    }
}
