package es.upm.tfg.reglas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/**
 * Inflación de la tienda (RF-17, CU-15): sube los precios el día 1 de cada mes sin perder los
 * decimales, una vez por mes, no toca el dinero real y se reinicia si el adulto cambia el precio.
 */
class InflacionTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioInflacion inflacion;

    private long categoria() {
        return jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
    }

    private long recompensa(Sesion adulto, String tipo, String precio) throws Exception {
        return id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"Premio","tipo":"%s","categoriaId":%d,%s}""".formatted(tipo, categoria(), precio))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private long precio(long recompensa) {
        return jdbc.sql("SELECT precio FROM recompensa WHERE id = ?").param(recompensa).query(Long.class).single();
    }

    @Test
    void subeCadaMesSinPerderDecimalesYSoloUnaVez() throws Exception {
        Sesion adulto = registrarFamilia();
        Sesion hijo = vincularHijo(adulto, altaHijo(adulto, "Lucía", 2016, "1234"));
        long helado = recompensa(adulto, "REGALO", "\"precio\":10");
        long euros = recompensa(adulto, "DINERO_REAL", "\"precioEuros\":5.00");
        long precioEuros = precio(euros);

        mvc.perform(con(adulto, get(fam(adulto) + "/reglas/inflacion"))).andExpect(status().isNotFound());
        LocalDate hoy = LocalDate.now(MADRID);
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/inflacion"), "{\"tipoMensualPb\":100}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximaSubida").value(hoy.withDayOfMonth(1).plusMonths(1).toString()));
        mvc.perform(con(hijo, get(fam(hijo) + "/reglas/inflacion")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tipoMensualPb").value(100));
        mvc.perform(con(hijo, json(put(fam(hijo) + "/reglas/inflacion"), "{\"tipoMensualPb\":2000}")))
                .andExpect(status().isForbidden());

        // Este mes no sube: empezó a contar hoy.
        assertThat(inflacion.aplicarFamilia(adulto.familiaId(), hoy)).isZero();
        // Cuatro días 1: 10 → 10,406 (sigue costando 10); al quinto, 10,510 → 11.
        inflacion.aplicarFamilia(adulto.familiaId(), hoy.plusMonths(4));
        assertThat(precio(helado)).isEqualTo(10);
        inflacion.aplicarFamilia(adulto.familiaId(), hoy.plusMonths(5));
        assertThat(precio(helado)).isEqualTo(11);
        assertThat(jdbc.sql("SELECT precio_exacto FROM recompensa WHERE id = ?").param(helado)
                .query(BigDecimal.class).single()).isEqualByComparingTo("10.5101");
        assertThat(inflacion.aplicarFamilia(adulto.familiaId(), hoy.plusMonths(5))).isZero();
        assertThat(precio(euros)).isEqualTo(precioEuros);

        mvc.perform(con(hijo, get(fam(hijo) + "/recompensas/{id}/precios", helado)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("ALTA"))
                .andExpect(jsonPath("$[1].motivo").value("INFLACION"))
                .andExpect(jsonPath("$[1].precio").value(11));

        // Si el adulto pone el precio a mano, se parte de él.
        mvc.perform(con(adulto, json(patch(fam(adulto) + "/recompensas/{id}", helado), "{\"precio\":20}")))
                .andExpect(status().isOk());
        assertThat(jdbc.sql("SELECT precio_exacto FROM recompensa WHERE id = ?").param(helado)
                .query(BigDecimal.class).optional()).isEmpty();
        inflacion.aplicarFamilia(adulto.familiaId(), hoy.plusMonths(6));
        assertThat(precio(helado)).isEqualTo(20);   // 20,2
    }

    @Test
    void desactivadaNoSube() throws Exception {
        Sesion adulto = registrarFamilia();
        long helado = recompensa(adulto, "REGALO", "\"precio\":100");
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/inflacion"), "{\"tipoMensualPb\":500,\"activa\":false}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(false))
                .andExpect(jsonPath("$.proximaSubida").doesNotExist());
        assertThat(inflacion.aplicarFamilia(adulto.familiaId(), LocalDate.now(MADRID).plusMonths(3))).isZero();
        assertThat(precio(helado)).isEqualTo(100);
    }
}
