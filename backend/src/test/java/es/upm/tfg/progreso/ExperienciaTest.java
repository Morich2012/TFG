package es.upm.tfg.progreso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.PruebaIntegracion;
import es.upm.tfg.reglas.ServicioIntereses;

/**
 * Experiencia, niveles y logros (RF-22, RF-23, CU-26): cada comportamiento da su experiencia una
 * sola vez, las tareas poca y el ahorro mucha, y los hitos de la familia (RF-43).
 */
class ExperienciaTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioIntereses intereses;

    private String progreso(Sesion s, long miembro) throws Exception {
        return mvc.perform(con(s, get(fam(s) + "/miembros/{id}/progreso", miembro)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private int experiencia(Sesion s, long miembro) throws Exception {
        return JsonPath.read(progreso(s, miembro), "$.experiencia");
    }

    private static boolean tiene(String progreso, String logro) {
        // Sin conseguir, conseguidoEn es null y no sale en el JSON.
        List<Object> fechas = JsonPath.read(progreso, "$.logros[?(@.codigo == '" + logro + "')].conseguidoEn");
        return !fechas.isEmpty();
    }

    /** Crea {@code n} tareas diarias para el hijo y aprueba todas las de hoy. */
    private void aprobarTareas(Sesion adulto, Sesion hijo, int n) throws Exception {
        for (int i = 0; i < n; i++) {
            mvc.perform(con(adulto, json(post(fam(adulto) + "/tareas"), """
                    {"titulo":"Hacer la cama","recompensa":10,"periodicidad":"DIARIA","hijos":[%d]}"""
                    .formatted(hijo.miembroId())))).andExpect(status().isCreated());
        }
        String hoy = mvc.perform(con(hijo, get(fam(hijo) + "/asignaciones")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (Number asignacion : JsonPath.<List<Number>>read(hoy, "$[*].id")) {
            mvc.perform(con(hijo, post(fam(hijo) + "/asignaciones/{id}/entregas", asignacion.longValue())))
                    .andExpect(status().isCreated());
            mvc.perform(con(adulto, json(post(fam(adulto) + "/asignaciones/{id}/revisiones", asignacion.longValue()),
                    "{\"resultado\":\"APROBADA\"}"))).andExpect(status().isCreated());
        }
    }

    private long crearHucha(Sesion hijo, long meta) throws Exception {
        return id(mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":%d}"
                .formatted(meta)))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.id");
    }

    private void aportar(Sesion hijo, long hucha, long cantidad) throws Exception {
        mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas/{id}/aportaciones", hucha),
                "{\"cantidad\":%d}".formatted(cantidad)))).andExpect(status().isCreated());
    }

    @Test
    void lasTareasDanPocaExperienciaYSoloTresAlDia() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);

        aprobarTareas(adulto, lucia, 4);

        // 3 tareas × 10 (la cuarta del día no da experiencia) + 10 del logro «Primer sueldo».
        String json = progreso(lucia, hijo);
        assertThat((int) JsonPath.read(json, "$.experiencia")).isEqualTo(40);
        assertThat(tiene(json, "PRIMERA_TAREA")).isTrue();
        assertThat(tiene(json, "PRIMERA_COMPRA")).isFalse();
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/eventos-experiencia", hijo).param("tamano", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(4))
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.contenido[0].descripcion").value("Tarea: Hacer la cama"));
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/eventos-experiencia", hijo).param("pagina", "1")
                        .param("tamano", "3")))
                .andExpect(jsonPath("$.contenido[0].motivo").value("LOGRO_PRIMERA_TAREA"))
                .andExpect(jsonPath("$.contenido[0].descripcion").value("Logro: Primer sueldo"))
                .andExpect(jsonPath("$.contenido[0].puntos").value(10));
    }

    @Test
    void ahorrarDaExperienciaUnaVezPorSemana() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META");
        ingresar(adulto, hijo, 100);

        long hucha = crearHucha(lucia, 1000);
        aportar(lucia, hucha, 10);
        aportar(lucia, hucha, 10);

        // 10 de «Hucha estrenada» + 40 por ahorrar esta semana (una sola vez).
        String json = progreso(lucia, hijo);
        assertThat((int) JsonPath.read(json, "$.experiencia")).isEqualTo(50);
        assertThat(tiene(json, "PRIMERA_HUCHA")).isTrue();
    }

    @Test
    void diezSemanasSeguidasAhorrandoDanAhorradorConstante() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META");
        ingresar(adulto, hijo, 100);
        long hucha = crearHucha(lucia, 1000);
        LocalDate lunes = LocalDate.now(MADRID).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int i = 1; i <= 9; i++) { // las nueve semanas anteriores, con una sin ahorro antes
            jdbc.sql("""
                    INSERT INTO evento_experiencia (familia_id, miembro_id, puntos, motivo, origen_tipo, origen_id)
                    VALUES (?, ?, 40, 'AHORRO_SEMANAL', 'SEMANA', ?)""")
                    .params(adulto.familiaId(), hijo, lunes.minusWeeks(i).toEpochDay()).update();
        }

        aportar(lucia, hucha, 10);

        assertThat(tiene(progreso(lucia, hijo), "AHORRADOR_CONSTANTE")).isTrue();
    }

    @Test
    void llenarUnaHuchaSoloCuentaSiLlevaUnaSemanaYSubeDeNivel() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META");
        ingresar(adulto, hijo, 100);

        // Recién creada: llenarla no da nada (si no, bastaría con una meta de 1 moneda).
        aportar(lucia, crearHucha(lucia, 20), 20);
        assertThat(tiene(progreso(lucia, hijo), "PRIMERA_META")).isFalse();

        long bici = crearHucha(lucia, 50);
        jdbc.sql("UPDATE cuenta SET creada_en = now() - interval '8 days' WHERE id = ?").param(bici).update();
        aportar(lucia, bici, 50);

        // 10 (hucha estrenada) + 40 (ahorro de la semana) + 100 (meta) + 50 («Objetivo cumplido»).
        String json = progreso(lucia, hijo);
        assertThat((int) JsonPath.read(json, "$.experiencia")).isEqualTo(200);
        assertThat((int) JsonPath.read(json, "$.nivel")).isEqualTo(2);
        assertThat((int) JsonPath.read(json, "$.experienciaNivelActual")).isEqualTo(100);
        assertThat((int) JsonPath.read(json, "$.experienciaSiguienteNivel")).isEqualTo(300);
        assertThat(tiene(json, "PRIMERA_META")).isTrue();
    }

    @Test
    void cobrarInteresDaExperienciaYSusLogros() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        activarMecanica(adulto, hijo, "HUCHA_META", "INTERES_SIMPLE");
        ingresar(adulto, hijo, 1000);
        aportar(lucia, crearHucha(lucia, 5000), 1000);
        mvc.perform(con(adulto, json(put(fam(adulto) + "/reglas/interes"),
                "{\"tipoPb\":200,\"modalidad\":\"SIMPLE\",\"periodicidad\":\"SEMANAL\"}"))).andExpect(status().isOk());
        int antes = experiencia(lucia, hijo);

        assertThat(intereses.liquidarFamilia(adulto.familiaId(), LocalDate.now(MADRID).plusWeeks(2))).isEqualTo(1);

        // 20 por el interés + 20 «Mi dinero trabaja» + 50 «Diez de regalo» (ha cobrado 20 monedas).
        String json = progreso(lucia, hijo);
        assertThat((int) JsonPath.read(json, "$.experiencia")).isEqualTo(antes + 90);
        assertThat(tiene(json, "PRIMER_INTERES")).isTrue();
        assertThat(tiene(json, "INTERES_10")).isTrue();
    }

    @Test
    void editarAlHijoNoPisaSuExperiencia() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        aprobarTareas(adulto, lucia, 1);

        mvc.perform(con(adulto, json(patch(fam(adulto) + "/miembros/{id}", hijo), "{\"nombre\":\"Lu\"}")))
                .andExpect(status().isOk());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/miembros/{id}/etapa", hijo), "{\"etapaFijada\":2}")))
                .andExpect(status().isOk());

        assertThat(experiencia(adulto, hijo)).isEqualTo(20);
    }

    @Test
    void cadaLogroDiceLoQueDaYPorDondeVa() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        LocalDate lunes = LocalDate.now(MADRID).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int i = 1; i <= 3; i++) { // tres semanas seguidas hasta la pasada; esta aún no
            jdbc.sql("""
                    INSERT INTO evento_experiencia (familia_id, miembro_id, puntos, motivo, origen_tipo, origen_id)
                    VALUES (?, ?, 40, 'AHORRO_SEMANAL', 'SEMANA', ?)""")
                    .params(adulto.familiaId(), hijo, lunes.minusWeeks(i).toEpochDay()).update();
        }

        String json = progreso(lucia, hijo);
        String constante = "$.logros[?(@.codigo == 'AHORRADOR_CONSTANTE')]";
        assertThat(JsonPath.<List<Integer>>read(json, constante + ".progreso")).containsExactly(3);
        assertThat(JsonPath.<List<Integer>>read(json, constante + ".meta")).containsExactly(10);
        assertThat(JsonPath.<List<Integer>>read(json, constante + ".bellotas")).containsExactly(0);
        assertThat(JsonPath.<List<Integer>>read(json, "$.logros[?(@.codigo == 'PRIMERA_TAREA')].puntos"))
                .containsExactly(10);
        // Los de una sola vez no tienen progreso.
        assertThat(JsonPath.<List<Object>>read(json, "$.logros[?(@.codigo == 'PRIMERA_TAREA')].progreso")).isEmpty();
    }

    @Test
    void losPadresPuedenPremiarCadaLogroConBellotasDesdeSuBanco() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"bellotasPorLogro\":5}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bellotasPorLogro").value(5));

        aprobarTareas(adulto, lucia, 1);

        // 10 de la tarea + 5 del logro «Primer sueldo», pagadas del banco como RECOMPENSA_LOGRO.
        assertThat(jdbc.sql("""
                SELECT m.cantidad FROM movimiento m JOIN cuenta c ON c.id = m.cuenta_destino_id
                 WHERE m.tipo = 'RECOMPENSA_LOGRO' AND c.titular_id = ?""").param(hijo).query(Long.class).list())
                .containsExactly(5L);
        assertThat(JsonPath.<List<Integer>>read(progreso(lucia, hijo),
                "$.logros[?(@.codigo == 'PRIMERA_TAREA')].bellotas")).containsExactly(5);
        mvc.perform(con(lucia, json(patch(fam(lucia)), "{\"bellotasPorLogro\":50}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void leerUnaLeccionDeArdiDaExperienciaUnaSolaVez() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        String leccion = fam(lucia) + "/miembros/{id}/lecciones/{mecanica}";

        mvc.perform(con(lucia, put(leccion, hijo, "TAREAS")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puntos").value(15))
                .andExpect(jsonPath("$.progreso.experiencia").value(15));
        mvc.perform(con(lucia, put(leccion, hijo, "TAREAS")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puntos").value(0));
        // Aún cerrada para ella, o de otro miembro: nada.
        mvc.perform(con(lucia, put(leccion, hijo, "INTERES_COMPUESTO"))).andExpect(status().isConflict());
        mvc.perform(con(adulto, put(leccion, hijo, "TAREAS"))).andExpect(status().isForbidden());
        mvc.perform(con(lucia, get(fam(lucia) + "/miembros/{id}/eventos-experiencia", hijo)))
                .andExpect(jsonPath("$.contenido[0].descripcion").value("Lección de Ardi completada"));
        assertThat(experiencia(lucia, hijo)).isEqualTo(15);
    }

    @Test
    void losHitosDicenQuienTieneCadaLogroYQuienFaltaSinPuntos() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2016, null);
        long pablo = altaHijo(adulto, "Pablo", 2018, null);
        Sesion sesionLucia = vincularHijo(adulto, lucia);
        aprobarTareas(adulto, sesionLucia, 1);

        String hitos = mvc.perform(con(sesionLucia, get(fam(sesionLucia) + "/hitos")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String tarea = "$[?(@.logro.codigo == 'PRIMERA_TAREA')]";
        assertThat(JsonPath.<List<List<Number>>>read(hitos, tarea + ".conseguidoPor").get(0))
                .extracting(Number::longValue).containsExactly(lucia);
        // Los adultos no aparecen entre los que faltan: el logro es de hijos.
        assertThat(JsonPath.<List<List<Number>>>read(hitos, tarea + ".faltan").get(0))
                .extracting(Number::longValue).containsExactly(pablo);
        assertThat(hitos).doesNotContain("experiencia").doesNotContain("puntos");
        mvc.perform(con(adulto, get(fam(adulto) + "/hitos")))
                .andExpect(jsonPath("$[?(@.logro.codigo == 'PRIMERA_META')].conseguidoPor[*]", empty()))
                .andExpect(jsonPath("$[?(@.logro.codigo == 'PRIMERA_META')].faltan[*]", contains(
                        (int) lucia, (int) pablo)));
    }

    @Test
    void unHijoNoVeLaExperienciaDeSuHermano() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2016, null);
        long pablo = altaHijo(adulto, "Pablo", 2018, null);
        Sesion sesionLucia = vincularHijo(adulto, lucia);

        mvc.perform(con(sesionLucia, get(fam(sesionLucia) + "/miembros/{id}/eventos-experiencia", pablo)))
                .andExpect(status().isNotFound());
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/eventos-experiencia", pablo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros/{id}/eventos-experiencia", pablo).param("tamano", "500")))
                .andExpect(status().isBadRequest());
    }
}
