package es.upm.tfg.tienda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Suscripciones semanales (V15). */
class SuscripcionesTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioSuscripciones suscripciones;

    private long recompensa(Sesion adulto, String nombre, long precio, boolean suscripcion) throws Exception {
        long categoria = jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = 'Chuches y caprichos'")
                .query(Long.class).single();
        return id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"%s\",\"tipo\":\"ACTIVIDAD\",\"categoriaId\":%d,\"precio\":%d,\"suscripcion\":%b}"
                        .formatted(nombre, categoria, precio, suscripcion))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.suscripcion").value(suscripcion))
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions suscribir(Sesion hijo, long recompensa) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/suscripciones"), "{\"recompensaId\":%d}".formatted(recompensa))));
    }

    private ResultActions estado(Sesion s, long id, String estado) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/suscripciones/{id}/estado", id), "{\"estado\":\"%s\"}".formatted(estado))));
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    private static LocalDate lunes(int semanas) {
        return LocalDate.now(ZoneId.of("Europe/Madrid")).with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(semanas);
    }

    @Test
    void seCobraCadaLunesSePausaSinSaldoYSeDaDeBaja() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2012, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long tablet = recompensa(adulto, "Tablet 30 min", 5, true);
        long helado = recompensa(adulto, "Helado", 5, false);
        ingresar(adulto, hijo, 12);

        suscribir(lucia, tablet).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, hijo, "SUSCRIPCIONES");
        suscribir(lucia, helado).andExpect(status().isConflict());
        // Una suscripción no se compra suelta.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/compras"), "{\"recompensaId\":%d}".formatted(tablet))))
                .andExpect(status().isConflict());

        long id = id(suscribir(lucia, tablet).andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioSemanal").value(5))
                .andExpect(jsonPath("$.alMes").value(22))
                .andExpect(jsonPath("$.alAnio").value(260))
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.cobros").value(1))
                .andExpect(jsonPath("$.proximoCobro").value(lunes(0).toString()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        suscribir(lucia, tablet).andExpect(status().isConflict());
        assertThat(monedero(hijo)).isEqualTo(7);
        // Cada cobro es una compra que el adulto entrega.
        mvc.perform(con(adulto, get(fam(adulto) + "/compras?estado=PEDIDA"))).andExpect(jsonPath("$.length()").value(1));

        // Lunes: 7 − 5 = 2. Lunes siguiente: no llega y se pausa.
        assertThat(suscripciones.cobrarFamilia(adulto.familiaId(), lunes(0))).isEqualTo(1);
        assertThat(monedero(hijo)).isEqualTo(2);
        assertThat(suscripciones.cobrarFamilia(adulto.familiaId(), lunes(1))).isZero();
        mvc.perform(con(lucia, get(fam(lucia) + "/suscripciones"))).andExpect(jsonPath("$[0].estado").value("PAUSADA"))
                .andExpect(jsonPath("$[0].gastado").value(10));

        // Reactivar cobra la semana; sin saldo no se puede.
        estado(lucia, id, "ACTIVA").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        ingresar(adulto, hijo, 10);
        estado(lucia, id, "ACTIVA").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.cobros").value(3));
        estado(adulto, id, "ACTIVA").andExpect(status().isConflict());

        // Baja: gana «Sin ataduras» y no se cobra más.
        estado(lucia, id, "CANCELADA").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADA"));
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'SIN_ATADURAS'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);
        assertThat(suscripciones.cobrarFamilia(adulto.familiaId(), lunes(3))).isZero();
        estado(lucia, id, "CANCELADA").andExpect(status().isConflict());
        mvc.perform(con(lucia, get(fam(lucia) + "/suscripciones"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(con(adulto, get(fam(adulto) + "/suscripciones?estado=CANCELADA"))).andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void retirarLaRecompensaCancelaLaSuscripcion() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Pablo", 2012, null);
        activarMecanica(adulto, hijo, "SUSCRIPCIONES");
        Sesion pablo = vincularHijo(adulto, hijo);
        long tele = recompensa(adulto, "Serie del viernes", 3, true);
        ingresar(adulto, hijo, 20);
        long id = id(suscribir(pablo, tele).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(adulto, delete(fam(adulto) + "/recompensas/{id}", tele))).andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT estado FROM suscripcion WHERE id = ?").param(id).query(String.class).single())
                .isEqualTo("CANCELADA");
        assertThat(suscripciones.cobrarFamilia(adulto.familiaId(), lunes(0))).isZero();
        assertThat(monedero(hijo)).isEqualTo(17);
    }
}
