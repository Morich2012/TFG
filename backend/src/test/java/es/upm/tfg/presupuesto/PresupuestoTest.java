package es.upm.tfg.presupuesto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/**
 * Presupuesto semanal (RF-21, CU-24, CU-25): lo gastado por partida, solo bajar límites con la semana
 * empezada, gasto sin partida, cierre una sola vez y experiencia solo si se planificó antes de gastar.
 */
class PresupuestoTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioPresupuestos presupuestos;

    private static LocalDate hoy() {
        return LocalDate.now(MADRID);
    }

    private static LocalDate esteLunes() {
        return hoy().with(DayOfWeek.MONDAY);
    }

    private long categoria(String nombre) {
        return jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = ?").param(nombre)
                .query(Long.class).single();
    }

    private String partidas(long chuches, long otros) {
        return """
                {"partidas":[{"categoriaId":%d,"limite":%d},{"categoriaId":%d,"limite":%d}]}"""
                .formatted(categoria("Chuches y caprichos"), chuches, categoria("Otros"), otros);
    }

    private ResultActions definir(Sesion s, long hijo, String semana, String cuerpo) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/miembros/{id}/presupuestos/{semana}", hijo, semana), cuerpo)));
    }

    /** El adulto publica una recompensa y el hijo la compra. */
    private void comprar(Sesion adulto, Sesion hijo, String categoria, long precio) throws Exception {
        long recompensa = id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Premio\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":%d}"
                        .formatted(categoria(categoria), precio))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(hijo, json(post(fam(hijo) + "/compras"), "{\"recompensaId\":%d}".formatted(recompensa))))
                .andExpect(status().isCreated());
    }

    private long experiencia(long hijo, String motivo) {
        return jdbc.sql("SELECT count(*) FROM evento_experiencia WHERE miembro_id = ? AND motivo = ?")
                .params(hijo, motivo).query(Long.class).single();
    }

    private boolean tieneLogro(long hijo, String logro) {
        return jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = ?")
                .params(hijo, logro).query(Long.class).single() > 0;
    }

    private Boolean cumplido(long hijo, LocalDate semana) {
        return jdbc.sql("SELECT cumplido FROM presupuesto WHERE hijo_id = ? AND semana = ?")
                .params(hijo, semana).query(Boolean.class).single();
    }

    @Test
    void elHijoPlanificaVeLoGastadoYAlCerrarGanaExperiencia() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long pablo = altaHijo(adulto, "Pablo", 2013, null);
        Sesion sLucia = vincularHijo(adulto, lucia);
        Sesion sPablo = vincularHijo(adulto, pablo);
        ingresar(adulto, lucia, 200);

        // Sin la mecánica (etapa 2, nivel 6) no puede; el adulto no hace el presupuesto del hijo.
        definir(sLucia, lucia, "actual", partidas(50, 20)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, lucia, "PRESUPUESTO");
        definir(adulto, lucia, "actual", partidas(50, 20)).andExpect(status().isForbidden());

        definir(sLucia, lucia, "actual", partidas(50, 20)).andExpect(status().isOk())
                .andExpect(jsonPath("$.semana").value(esteLunes().toString()))
                .andExpect(jsonPath("$.cerrado").value(false))
                .andExpect(jsonPath("$.cumplido").doesNotExist())
                .andExpect(jsonPath("$.cuentaParaLogros").value(true))
                .andExpect(jsonPath("$.partidas.length()").value(2));
        comprar(adulto, sLucia, "Chuches y caprichos", 20);

        mvc.perform(con(sLucia, get(fam(sLucia) + "/miembros/{id}/presupuestos/actual", lucia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partidas[0].categoria.nombre").value("Chuches y caprichos"))
                .andExpect(jsonPath("$.partidas[0].limite").value(50))
                .andExpect(jsonPath("$.partidas[0].gastado").value(20))
                .andExpect(jsonPath("$.partidas[0].porcentaje").value(40.0))
                .andExpect(jsonPath("$.partidas[1].gastado").value(0));
        // El adulto lo ve; otro hijo no.
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/presupuestos/{s}", lucia, esteLunes())))
                .andExpect(status().isOk());
        mvc.perform(con(sPablo, get(fam(sPablo) + "/miembros/{id}/presupuestos/actual", lucia)))
                .andExpect(status().isNotFound());
        mvc.perform(con(sPablo, get(fam(sPablo) + "/miembros/{id}/presupuestos/actual", pablo)))
                .andExpect(status().isNotFound());

        // Empezada la semana: bajar sí, subir o añadir partidas no.
        definir(sLucia, lucia, "actual", partidas(60, 20)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        definir(sLucia, lucia, "actual", """
                {"partidas":[{"categoriaId":%d,"limite":40},{"categoriaId":%d,"limite":5}]}"""
                .formatted(categoria("Chuches y caprichos"), categoria("Ropa")))
                .andExpect(status().isConflict());
        definir(sLucia, lucia, "actual", partidas(30, 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.partidas[0].porcentaje").value(66.7));

        // La semana que viene se puede rehacer como se quiera.
        String siguiente = esteLunes().plusWeeks(1).toString();
        definir(sLucia, lucia, siguiente, partidas(10, 10)).andExpect(status().isOk());
        definir(sLucia, lucia, siguiente, partidas(80, 10)).andExpect(status().isOk())
                .andExpect(jsonPath("$.partidas[0].limite").value(80));

        // Cierre: una sola vez, con experiencia y el logro «Cuentas claras».
        long f = adulto.familiaId();
        assertThat(presupuestos.cerrarFamilia(f, hoy())).isZero();
        assertThat(presupuestos.cerrarFamilia(f, esteLunes().plusWeeks(1))).isEqualTo(1);
        assertThat(presupuestos.cerrarFamilia(f, esteLunes().plusWeeks(1))).isZero();
        assertThat(cumplido(lucia, esteLunes())).isTrue();
        assertThat(experiencia(lucia, "PRESUPUESTO_CUMPLIDO")).isEqualTo(1);
        assertThat(tieneLogro(lucia, "SEMANA_EN_PRESUPUESTO")).isTrue();
        assertThat(tieneLogro(lucia, "CUATRO_SEMANAS_PRESUPUESTO")).isFalse();
    }

    @Test
    void gastarSinPartidaIncumpleYPlanificarDespuesDeGastarNoDaExperiencia() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long pablo = altaHijo(adulto, "Pablo", 2013, null);
        Sesion sLucia = vincularHijo(adulto, lucia);
        Sesion sPablo = vincularHijo(adulto, pablo);
        activarMecanica(adulto, lucia, "PRESUPUESTO");
        activarMecanica(adulto, pablo, "PRESUPUESTO");
        ingresar(adulto, lucia, 100);
        ingresar(adulto, pablo, 100);

        // Pablo planifica, pero gasta en una categoría sin partida.
        definir(sPablo, pablo, "actual", partidas(50, 20)).andExpect(status().isOk());
        comprar(adulto, sPablo, "Ropa", 15);
        mvc.perform(con(sPablo, get(fam(sPablo) + "/miembros/{id}/presupuestos/actual", pablo)))
                .andExpect(jsonPath("$.partidas.length()").value(3))
                .andExpect(jsonPath("$.partidas[2].categoria.nombre").value("Ropa"))
                .andExpect(jsonPath("$.partidas[2].limite").value(0))
                .andExpect(jsonPath("$.partidas[2].gastado").value(15));

        // Lucía gasta primero y hace el presupuesto después, con margen: se cumple pero no cuenta.
        comprar(adulto, sLucia, "Chuches y caprichos", 30);
        definir(sLucia, lucia, "actual", partidas(50, 20)).andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaParaLogros").value(false));

        long f = adulto.familiaId();
        assertThat(presupuestos.cerrarFamilia(f, esteLunes().plusWeeks(1))).isEqualTo(2);
        assertThat(cumplido(pablo, esteLunes())).isFalse();
        assertThat(cumplido(lucia, esteLunes())).isTrue();
        assertThat(experiencia(pablo, "PRESUPUESTO_CUMPLIDO")).isZero();
        assertThat(experiencia(lucia, "PRESUPUESTO_CUMPLIDO")).isZero();
        assertThat(tieneLogro(lucia, "SEMANA_EN_PRESUPUESTO")).isFalse();
    }

    @Test
    void cuatroSemanasSeguidasDanElLogroPlanificador() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long f = adulto.familiaId();
        long chuches = categoria("Chuches y caprichos");
        // Cuatro semanas pasadas planificadas a tiempo y sin gastos.
        for (int i = 4; i >= 1; i--) {
            LocalDate lunes = esteLunes().minusWeeks(i);
            long id = jdbc.sql("""
                    INSERT INTO presupuesto (familia_id, hijo_id, semana, creado_en)
                    VALUES (?, ?, ?, ?) RETURNING id""")
                    .params(f, lucia, lunes, java.sql.Timestamp.from(lunes.minusDays(1).atStartOfDay(MADRID).toInstant()))
                    .query(Long.class).single();
            jdbc.sql("INSERT INTO partida_presupuesto (presupuesto_id, categoria_id, limite) VALUES (?, ?, 10)")
                    .params(id, chuches).update();
        }
        assertThat(presupuestos.cerrarFamilia(f, hoy())).isEqualTo(4);
        assertThat(experiencia(lucia, "PRESUPUESTO_CUMPLIDO")).isEqualTo(4);
        assertThat(tieneLogro(lucia, "CUATRO_SEMANAS_PRESUPUESTO")).isTrue();

        // Una semana cerrada se ve con su resultado, pero ya no se cambia.
        Sesion sLucia = vincularHijo(adulto, lucia);
        activarMecanica(adulto, lucia, "PRESUPUESTO");
        String pasada = esteLunes().minusWeeks(1).toString();
        mvc.perform(con(sLucia, get(fam(sLucia) + "/miembros/{id}/presupuestos/{s}", lucia, pasada)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cerrado").value(true))
                .andExpect(jsonPath("$.cumplido").value(true));
        definir(sLucia, lucia, pasada, partidas(10, 10)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SEMANA_CERRADA"));
    }

    @Test
    void validaciones() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        Sesion sLucia = vincularHijo(adulto, lucia);
        activarMecanica(adulto, lucia, "PRESUPUESTO");
        long chuches = categoria("Chuches y caprichos");

        definir(sLucia, lucia, esteLunes().plusDays(1).toString(), partidas(1, 1)).andExpect(status().isBadRequest());
        definir(sLucia, lucia, "mañana", partidas(1, 1)).andExpect(status().isBadRequest());
        definir(sLucia, lucia, esteLunes().plusWeeks(5).toString(), partidas(1, 1)).andExpect(status().isBadRequest());
        definir(sLucia, lucia, "actual", "{\"partidas\":[]}").andExpect(status().isBadRequest());
        definir(sLucia, lucia, "actual", """
                {"partidas":[{"categoriaId":%d,"limite":1},{"categoriaId":%d,"limite":2}]}"""
                .formatted(chuches, chuches)).andExpect(status().isBadRequest());
        definir(sLucia, lucia, "actual", "{\"partidas\":[{\"categoriaId\":999999,\"limite\":1}]}")
                .andExpect(status().isBadRequest());
        definir(sLucia, lucia, "actual", "{\"partidas\":[{\"categoriaId\":%d,\"limite\":-1}]}".formatted(chuches))
                .andExpect(status().isBadRequest());
        mvc.perform(con(sLucia, get(fam(sLucia) + "/miembros/{id}/presupuestos/actual", lucia)))
                .andExpect(status().isNotFound());
        assertThat(ServicioPresupuestos.porcentaje(0, 0)).isZero();
        assertThat(ServicioPresupuestos.porcentaje(5, 0)).isEqualTo(100);
        assertThat(ServicioPresupuestos.porcentaje(1, 3)).isEqualTo(33.3);
    }
}
