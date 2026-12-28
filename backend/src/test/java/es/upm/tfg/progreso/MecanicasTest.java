package es.upm.tfg.progreso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;
import es.upm.tfg.reglas.ServicioIntereses;

/**
 * Mecánicas por etapa y nivel (RF-25, RF-34) y la etiqueta x-mecanica del contrato: un hijo solo usa
 * lo que tiene desbloqueado y los padres pueden adelantar, desactivar o fijar la etapa.
 */
class MecanicasTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioIntereses intereses;

    @Autowired
    ServicioMecanicas mecanicas;

    /**
     * Una mecánica del catálogo sin implementar, para probar NO_DISPONIBLE ahora que todas las del
     * diseño lo están. Va al final del orden (etapa 3, nivel 20) para no cambiar el resto.
     */
    @BeforeEach
    void mecanicaSinHacer() {
        jdbc.sql("""
                INSERT INTO mecanica (codigo, nombre, concepto, area_pisa, etapa, nivel_minimo, implementada)
                VALUES ('PRUEBA_SIN_HACER', 'Prueba', 'Prueba', 'PF', 3, 20, FALSE) ON CONFLICT DO NOTHING""").update();
        mecanicas.olvidarCatalogo();
    }

    /** Año de nacimiento de un hijo que cumple {@code edad} años este año. */
    private static int nacidoHace(int edad) {
        return Year.now(ZoneId.of("Europe/Madrid")).getValue() - edad;
    }

    private String mecanicas(Sesion s, long miembro) throws Exception {
        return mvc.perform(con(s, get(fam(s) + "/miembros/{id}/mecanicas", miembro)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions ajustar(Sesion s, long miembro, String codigo, String ajuste) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/miembros/{id}/mecanicas/{codigo}", miembro, codigo),
                "{\"ajuste\":\"%s\"}".formatted(ajuste))));
    }

    private ResultActions fijarEtapa(Sesion s, long miembro, String etapa) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/miembros/{id}/etapa", miembro),
                "{\"etapaFijada\":%s}".formatted(etapa))));
    }

    private ResultActions crearHucha(Sesion hijo) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":100}")));
    }

    private static String estado(String json, String codigo) {
        return com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(json,
                "$[?(@.codigo == '" + codigo + "')].estado").get(0);
    }

    private static String desbloqueo(String json, String codigo) {
        return com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(json,
                "$[?(@.codigo == '" + codigo + "')].desbloqueo").get(0);
    }

    @Test
    void unHijoNuevoSoloTieneLoDeSuNivelYElRestoDiceCuandoSeAbre() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(8), null);
        Sesion lucia = vincularHijo(adulto, hijo);

        String json = mecanicas(lucia, hijo);
        assertThat(estado(json, "TIENDA")).isEqualTo("DESBLOQUEADA");
        assertThat(estado(json, "HUCHA_META")).isEqualTo("BLOQUEADA");
        assertThat(desbloqueo(json, "HUCHA_META")).isEqualTo("Se desbloquea en el nivel 2");
        assertThat(desbloqueo(json, "INTERES_SIMPLE")).isEqualTo("Se desbloquea a partir de los 9 años, en el nivel 5");
        assertThat(estado(json, "HUCHA_SOLIDARIA")).isEqualTo("BLOQUEADA");
        assertThat(desbloqueo(json, "HUCHA_SOLIDARIA")).isEqualTo("Se desbloquea en el nivel 3");
        assertThat(estado(json, "PRUEBA_SIN_HACER")).isEqualTo("NO_DISPONIBLE");
        // El catálogo va en el orden en que se desbloquea.
        assertThat(com.jayway.jsonpath.JsonPath.<String>read(json, "$[0].codigo")).isIn("MONEDERO", "PAGA", "TAREAS", "TIENDA");

        crearHucha(lucia)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"))
                .andExpect(jsonPath("$.detail").value("Hucha con meta: Se desbloquea en el nivel 2"));
    }

    @Test
    void losPadresAdelantanYDesactivanMecanicasYVuelvenAAutomatica() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(10), null);
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 100);

        ajustar(adulto, hijo, "HUCHA_META", "ACTIVADA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DESBLOQUEADA"))
                .andExpect(jsonPath("$.ajuste").value("ACTIVADA"));
        crearHucha(lucia).andExpect(status().isCreated());

        ajustar(adulto, hijo, "TIENDA", "DESACTIVADA")
                .andExpect(jsonPath("$.estado").value("BLOQUEADA"))
                .andExpect(jsonPath("$.desbloqueo").value("Tus padres la han desactivado por ahora"));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/canjes"), "{\"cantidad\":10}")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));

        ajustar(adulto, hijo, "TIENDA", "AUTOMATICA")
                .andExpect(jsonPath("$.estado").value("DESBLOQUEADA"))
                .andExpect(jsonPath("$.ajuste").value("AUTOMATICA"));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/canjes"), "{\"cantidad\":10}")))
                .andExpect(status().isCreated());
    }

    @Test
    void soloLosAdultosAjustanYUnHijoSoloVeLasSuyas() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(10), null);
        long hermano = altaHijo(adulto, "Pablo", nacidoHace(12), null);
        Sesion lucia = vincularHijo(adulto, hijo);

        ajustar(lucia, hijo, "HUCHA_META", "ACTIVADA").andExpect(status().isForbidden());
        fijarEtapa(lucia, hijo, "3").andExpect(status().isForbidden());
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/mecanicas", hermano)))
                .andExpect(status().isNotFound());
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/progreso", hermano)))
                .andExpect(status().isNotFound());

        Sesion otra = registrarFamilia();
        ajustar(otra, hijo, "HUCHA_META", "ACTIVADA").andExpect(status().isNotFound());
        ajustar(adulto, hijo, "NO_EXISTE", "ACTIVADA").andExpect(status().isNotFound());
        ajustar(adulto, hijo, "PRUEBA_SIN_HACER", "ACTIVADA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        ajustar(adulto, adulto.miembroId(), "HUCHA_META", "ACTIVADA").andExpect(status().isBadRequest());
        ajustar(adulto, hijo, "HUCHA_META", "QUIZA").andExpect(status().isBadRequest());
    }

    @Test
    void losAdultosTienenTodoDesbloqueado() throws Exception {
        Sesion adulto = registrarFamilia();
        String json = mecanicas(adulto, adulto.miembroId());
        assertThat(estado(json, "INTERES_COMPUESTO")).isEqualTo("DESBLOQUEADA");
        assertThat(estado(json, "PRUEBA_SIN_HACER")).isEqualTo("NO_DISPONIBLE");
    }

    @Test
    void alFijarLaEtapaSeAbreLoDeLasAnterioresYLoDeLaSuyaVaPorNivel() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(8), null);
        Sesion lucia = vincularHijo(adulto, hijo);

        fijarEtapa(adulto, hijo, "3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etapa").value(3))
                .andExpect(jsonPath("$.etapaFijada").value(3))
                .andExpect(jsonPath("$.nombreEtapa").value("Mi dinero crece"))
                .andExpect(jsonPath("$.nivel").value(1));
        String json = mecanicas(lucia, hijo);
        assertThat(estado(json, "HUCHA_META")).isEqualTo("DESBLOQUEADA");       // etapa 1
        assertThat(estado(json, "HUCHA_BLOQUEADA")).isEqualTo("DESBLOQUEADA");  // etapa 2
        assertThat(desbloqueo(json, "INTERES_COMPUESTO")).isEqualTo("Se desbloquea en el nivel 10"); // etapa 3
        assertThat(desbloqueo(json, "PRESTAMOS")).isEqualTo("Se desbloquea en el nivel 12");
        assertThat(desbloqueo(json, "PRUEBA_SIN_HACER")).isEqualTo("Próximamente");

        fijarEtapa(adulto, hijo, "1").andExpect(jsonPath("$.etapa").value(1));
        json = mecanicas(lucia, hijo);
        assertThat(desbloqueo(json, "INTERES_SIMPLE")).isEqualTo("Se desbloquea cuando tus padres lo decidan");

        fijarEtapa(adulto, hijo, "null")
                .andExpect(jsonPath("$.etapa").value(1))
                .andExpect(jsonPath("$.etapaFijada").doesNotExist());
        fijarEtapa(adulto, hijo, "6").andExpect(status().isBadRequest());
        fijarEtapa(adulto, adulto.miembroId(), "2").andExpect(status().isBadRequest());
    }

    @Test
    void elProgresoTraeLaExperienciaDelNivelYElCatalogoDeLogros() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(10), null);
        Sesion lucia = vincularHijo(adulto, hijo);
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/progreso", hijo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miembroId").value(hijo))
                .andExpect(jsonPath("$.nivel").value(1))
                .andExpect(jsonPath("$.experiencia").value(0))
                .andExpect(jsonPath("$.experienciaNivelActual").value(0))
                .andExpect(jsonPath("$.experienciaSiguienteNivel").value(100))
                .andExpect(jsonPath("$.etapa").value(1))
                .andExpect(jsonPath("$.nombreEtapa").value("Mi primer dinero"))
                .andExpect(jsonPath("$.logros.length()").value(20)) // con «En equipo» (V25)
                .andExpect(jsonPath("$.logros[0].conseguidoEn").doesNotExist());
    }

    @Test
    void sinLaMecanicaDeInteresElPeriodoSeCierraSinPagar() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", nacidoHace(10), null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META");
        ingresar(adulto, hijo, 1000);
        long hucha = id(crearHucha(lucia).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas/{id}/aportaciones", hucha), "{\"cantidad\":1000}")))
                .andExpect(status().isCreated());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/interes"),
                "{\"tipoPb\":1000,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}")))
                .andExpect(status().isOk());

        LocalDate dia = LocalDate.now(ZoneId.of("Europe/Madrid")).plusWeeks(2);
        intereses.liquidarFamilia(adulto.familiaId(), dia);
        assertThat(saldo(hucha)).isEqualTo(1000);

        // Al desbloquearla cobra desde entonces, sin atrasos de los periodos ya cerrados.
        activarMecanica(adulto, hijo, "INTERES_SIMPLE");
        intereses.liquidarFamilia(adulto.familiaId(), dia);
        assertThat(saldo(hucha)).isEqualTo(1000);
        intereses.liquidarFamilia(adulto.familiaId(), dia.plusWeeks(1));
        assertThat(saldo(hucha)).isEqualTo(1100);
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }
}
