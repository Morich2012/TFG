package es.upm.tfg.retos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/**
 * Retos semanales (RF-24): proponer, aceptar, retirar solo lo no aceptado, uno por semana, progreso
 * con las cuentas del libro y cierre (superado con su pago y experiencia, fallado o caducado).
 */
class RetosTest extends PruebaIntegracion {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioRetos retos;

    private static LocalDate esteLunes() {
        return LocalDate.now(MADRID).with(DayOfWeek.MONDAY);
    }

    private long categoria(String nombre) {
        return jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = ?").param(nombre)
                .query(Long.class).single();
    }

    private ResultActions proponer(Sesion s, String cuerpo) throws Exception {
        return mvc.perform(con(s, json(post(fam(s) + "/retos"), cuerpo)));
    }

    private long propuesto(Sesion adulto, String cuerpo) throws Exception {
        return id(proponer(adulto, cuerpo).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions aceptar(Sesion s, long reto) throws Exception {
        return mvc.perform(con(s, put(fam(s) + "/retos/{id}/aceptacion", reto)));
    }

    private ResultActions ver(Sesion s, long reto) throws Exception {
        return mvc.perform(con(s, get(fam(s) + "/retos/{id}", reto)));
    }

    private long hucha(Sesion hijo) throws Exception {
        return id(mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas"), "{\"nombre\":\"Bici\",\"meta\":1000}")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void aportar(Sesion hijo, long hucha, long cantidad) throws Exception {
        mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas/{id}/aportaciones", hucha),
                "{\"cantidad\":%d}".formatted(cantidad)))).andExpect(status().isCreated());
    }

    private void comprar(Sesion adulto, Sesion hijo, String categoria, long precio) throws Exception {
        long recompensa = id(mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"),
                "{\"nombre\":\"Premio\",\"tipo\":\"REGALO\",\"categoriaId\":%d,\"precio\":%d}"
                        .formatted(categoria(categoria), precio))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(hijo, json(post(fam(hijo) + "/compras"), "{\"recompensaId\":%d}".formatted(recompensa))))
                .andExpect(status().isCreated());
    }

    private String estado(long reto) {
        return jdbc.sql("SELECT estado FROM reto WHERE id = ?").param(reto).query(String.class).single();
    }

    private long saldoMonedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void elHijoAceptaVaViendoSuProgresoYAlSuperarloCobra() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long pablo = altaHijo(adulto, "Pablo", 2013, null);
        Sesion sLucia = vincularHijo(adulto, lucia);
        Sesion sPablo = vincularHijo(adulto, pablo);
        ingresar(adulto, lucia, 100);
        String ahorrar = "{\"hijoId\":%d,\"tipo\":\"AHORRAR_CANTIDAD\",\"objetivo\":50,\"recompensa\":30}".formatted(lucia);

        // Sin huchas no tiene sentido un reto de ahorrar en ellas; un hijo no propone retos.
        proponer(adulto, ahorrar).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("Lucía")));
        activarMecanica(adulto, lucia, "HUCHA_META");
        proponer(sLucia, ahorrar).andExpect(status().isForbidden());

        long reto = id(proponer(adulto, ahorrar).andExpect(status().isCreated())
                .andExpect(header().string("Location", Matchers.containsString("/retos/")))
                .andExpect(jsonPath("$.estado").value("PROPUESTO"))
                .andExpect(jsonPath("$.semana").value(esteLunes().toString()))
                .andExpect(jsonPath("$.puntos").value(ServicioRetos.PUNTOS_RETO))
                .andExpect(jsonPath("$.descripcion").value("Mete al menos 50 bellotas en tus huchas esta semana"))
                .andExpect(jsonPath("$.progreso").doesNotExist())
                .andReturn().getResponse().getContentAsString(), "$.id");
        // Uno por semana.
        proponer(adulto, ahorrar).andExpect(status().isConflict());

        // Cada hijo ve solo los suyos y solo él acepta los suyos.
        mvc.perform(con(sPablo, get(fam(sPablo) + "/retos"))).andExpect(jsonPath("$.length()").value(0));
        ver(sPablo, reto).andExpect(status().isNotFound());
        aceptar(sPablo, reto).andExpect(status().isNotFound());
        mvc.perform(con(sLucia, get(fam(sLucia) + "/retos"))).andExpect(jsonPath("$.length()").value(1));
        aceptar(sLucia, reto).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACEPTADO"))
                .andExpect(jsonPath("$.progreso.valor").value(0))
                .andExpect(jsonPath("$.progreso.vaBien").value(false));
        aceptar(sLucia, reto).andExpect(status().isConflict());
        // Aceptado es un trato: el adulto ya no lo retira.
        mvc.perform(con(adulto, put(fam(adulto) + "/retos/{id}/retirada", reto))).andExpect(status().isConflict());

        long bici = hucha(sLucia);
        aportar(sLucia, bici, 30);
        ver(sLucia, reto).andExpect(jsonPath("$.progreso.valor").value(30))
                .andExpect(jsonPath("$.progreso.vaBien").value(false));
        aportar(sLucia, bici, 30);
        ver(adulto, reto).andExpect(jsonPath("$.progreso.valor").value(60))
                .andExpect(jsonPath("$.progreso.vaBien").value(true));

        // Cierre: una vez, con su pago y su experiencia.
        long antes = saldoMonedero(lucia);
        assertThat(retos.resolverFamilia(adulto.familiaId(), LocalDate.now(MADRID))).isZero();
        assertThat(retos.resolverFamilia(adulto.familiaId(), esteLunes().plusWeeks(1))).isEqualTo(1);
        assertThat(retos.resolverFamilia(adulto.familiaId(), esteLunes().plusWeeks(1))).isZero();
        assertThat(estado(reto)).isEqualTo("SUPERADO");
        assertThat(saldoMonedero(lucia)).isEqualTo(antes + 30);
        assertThat(jdbc.sql("""
                SELECT count(*) FROM movimiento m JOIN reto r ON r.movimiento_id = m.id
                 WHERE r.id = ? AND m.tipo = 'RECOMPENSA_RETO' AND m.cantidad = 30""")
                .param(reto).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM evento_experiencia WHERE miembro_id = ? AND motivo = 'RETO_SUPERADO'")
                .param(lucia).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'PRIMER_RETO'")
                .param(lucia).query(Long.class).single()).isEqualTo(1);
        ver(sLucia, reto).andExpect(jsonPath("$.estado").value("SUPERADO"))
                .andExpect(jsonPath("$.progreso").doesNotExist());
        // En el historial de puntos sale una frase, nunca el código interno.
        mvc.perform(con(sLucia, get(fam(sLucia) + "/miembros/{id}/eventos-experiencia", lucia)))
                .andExpect(jsonPath("$.contenido[?(@.motivo == 'RETO_SUPERADO')].descripcion")
                        .value(org.hamcrest.Matchers.contains("Reto superado")));
    }

    @Test
    void fallarCaducarYRetirar() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long pablo = altaHijo(adulto, "Pablo", 2013, null);
        Sesion sPablo = vincularHijo(adulto, pablo);

        long tareas = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"recompensa\":20}"
                .formatted(pablo));
        aceptar(sPablo, tareas).andExpect(status().isOk());
        long saldo = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"SALDO_MINIMO\",\"objetivo\":10,\"recompensa\":20}"
                .formatted(lucia));
        // Retirar uno no aceptado deja proponer otro esa semana.
        String siguiente = esteLunes().plusWeeks(1).toString();
        String tasa = "{\"hijoId\":%d,\"tipo\":\"TASA_AHORRO\",\"objetivo\":50,\"recompensa\":20,\"semana\":\"%s\"}"
                .formatted(lucia, siguiente);
        long retirado = propuesto(adulto, tasa);
        mvc.perform(con(adulto, put(fam(adulto) + "/retos/{id}/retirada", retirado))).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RETIRADO"));
        propuesto(adulto, tasa);
        mvc.perform(con(adulto, get(fam(adulto) + "/retos").param("hijoId", String.valueOf(lucia))
                .param("estado", "RETIRADO"))).andExpect(jsonPath("$.length()").value(1));

        assertThat(retos.resolverFamilia(adulto.familiaId(), esteLunes().plusWeeks(1))).isEqualTo(2);
        assertThat(estado(tareas)).isEqualTo("FALLADO");
        assertThat(estado(saldo)).isEqualTo("CADUCADO");
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE tipo = 'RECOMPENSA_RETO' AND familia_id = ?")
                .param(adulto.familiaId()).query(Long.class).single()).isZero();
    }

    @Test
    void cadaTipoSeCompruebaConElLibro() throws Exception {
        Sesion adulto = registrarFamilia();
        long[] hijos = new long[4];
        Sesion[] sesiones = new Sesion[4];
        for (int i = 0; i < hijos.length; i++) {
            hijos[i] = altaHijo(adulto, "Hijo " + i, 2014, null);
            sesiones[i] = vincularHijo(adulto, hijos[i]);
            if (i != 2) {
                ingresar(adulto, hijos[i], 100);
            }
        }
        // Al hijo 2 le llegaron sus 100 monedas la semana pasada: empieza la semana con 100.
        jdbc.sql("""
                INSERT INTO movimiento (familia_id, cuenta_origen_id, cuenta_destino_id, cantidad, tipo, concepto, creado_en)
                SELECT b.familia_id, b.id, m.id, 100, 'AJUSTE_MANUAL', 'Paga de prueba', now() - interval '8 days'
                  FROM cuenta b JOIN cuenta m ON m.familia_id = b.familia_id
                 WHERE b.tipo = 'BANCO' AND m.tipo = 'MONEDERO' AND m.titular_id = ?""").param(hijos[2]).update();
        long chuches = categoria("Chuches y caprichos");
        long ropa = categoria("Ropa");

        // 0: no gastar en chuches, y gasta en ropa: va bien.
        long noGastar = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"NO_GASTAR_EN_CATEGORIA\",\"categoriaId\":%d,\"recompensa\":5}"
                .formatted(hijos[0], chuches));
        aceptar(sesiones[0], noGastar).andExpect(status().isOk());
        comprar(adulto, sesiones[0], "Ropa", 20);
        ver(sesiones[0], noGastar).andExpect(jsonPath("$.progreso.valor").value(0))
                .andExpect(jsonPath("$.progreso.vaBien").value(true));
        comprar(adulto, sesiones[0], "Chuches y caprichos", 5);
        ver(sesiones[0], noGastar).andExpect(jsonPath("$.progreso.valor").value(5))
                .andExpect(jsonPath("$.progreso.vaBien").value(false));

        // 1: tasa de ahorro del 50 %: ingresa 100 y gasta 20 → 80 %.
        long tasa = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"TASA_AHORRO\",\"objetivo\":50,\"recompensa\":5}"
                .formatted(hijos[1]));
        aceptar(sesiones[1], tasa).andExpect(status().isOk());
        comprar(adulto, sesiones[1], "Ropa", 20);
        ver(sesiones[1], tasa).andExpect(jsonPath("$.progreso.valor").value(80))
                .andExpect(jsonPath("$.progreso.vaBien").value(true));

        // 2: el monedero no baja de 90: tenía 100 y gasta 20 → mínimo 80.
        long minimo = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"SALDO_MINIMO\",\"objetivo\":90,\"recompensa\":5}"
                .formatted(hijos[2]));
        aceptar(sesiones[2], minimo).andExpect(status().isOk());
        ver(sesiones[2], minimo).andExpect(jsonPath("$.progreso.valor").value(100))
                .andExpect(jsonPath("$.progreso.vaBien").value(true));
        comprar(adulto, sesiones[2], "Ropa", 20);
        ver(sesiones[2], minimo).andExpect(jsonPath("$.progreso.valor").value(80))
                .andExpect(jsonPath("$.progreso.vaBien").value(false));

        // 3: gastar menos que la semana pasada en ropa (la pasada gastó 0): imposible.
        long menos = propuesto(adulto, "{\"hijoId\":%d,\"tipo\":\"GASTAR_MENOS\",\"categoriaId\":%d,\"recompensa\":5}"
                .formatted(hijos[3], ropa));
        aceptar(sesiones[3], menos).andExpect(status().isOk());
        ver(sesiones[3], menos).andExpect(jsonPath("$.progreso.valor").value(0))
                .andExpect(jsonPath("$.progreso.referencia").value(0))
                .andExpect(jsonPath("$.progreso.vaBien").value(false))
                .andExpect(jsonPath("$.descripcion").value("Gasta menos en «Ropa» que la semana pasada"));

        // Al cerrar: superan el de la tasa; fallan los demás.
        retos.resolverFamilia(adulto.familiaId(), esteLunes().plusWeeks(1));
        assertThat(estado(noGastar)).isEqualTo("FALLADO");
        assertThat(estado(tasa)).isEqualTo("SUPERADO");
        assertThat(estado(minimo)).isEqualTo("FALLADO");
        assertThat(estado(menos)).isEqualTo("FALLADO");
    }

    @Test
    void validaciones() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2015, null);
        long chuches = categoria("Chuches y caprichos");
        String base = "{\"hijoId\":%d,\"recompensa\":10,%s}";

        proponer(adulto, base.formatted(lucia, "\"tipo\":\"COMPLETAR_TAREAS\"")).andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"NO_TOCAR_HUCHA\",\"objetivo\":3"))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"TASA_AHORRO\",\"objetivo\":101"))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"NO_GASTAR_EN_CATEGORIA\""))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"categoriaId\":" + chuches))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"NO_GASTAR_EN_CATEGORIA\",\"categoriaId\":999999"))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"semana\":\""
                + esteLunes().plusDays(2) + "\"")).andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"semana\":\""
                + esteLunes().minusWeeks(1) + "\"")).andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"semana\":\""
                + esteLunes().plusWeeks(5) + "\"")).andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(adulto.miembroId(), "\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3"))
                .andExpect(status().isBadRequest());
        proponer(adulto, "{\"hijoId\":%d,\"tipo\":\"COMPLETAR_TAREAS\",\"objetivo\":3,\"recompensa\":0}".formatted(lucia))
                .andExpect(status().isBadRequest());
        proponer(adulto, base.formatted(lucia, "\"tipo\":\"CUMPLIR_PRESUPUESTO\"")).andExpect(status().isBadRequest());
    }
}
