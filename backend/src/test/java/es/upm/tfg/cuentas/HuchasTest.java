package es.upm.tfg.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Huchas con meta por la API: crear, aportar, retirar, cerrar (RF-18). */
class HuchasTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioDesbloqueos desbloqueos;

    private long crearHucha(Sesion hijo, String cuerpo) throws Exception {
        return id(mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas"), cuerpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions aportar(Sesion hijo, long hucha, long cantidad, String clave) throws Exception {
        var peticion = json(post(fam(hijo) + "/huchas/{id}/aportaciones", hucha), "{\"cantidad\":%d}".formatted(cantidad));
        if (clave != null) {
            peticion = peticion.header("Idempotency-Key", clave);
        }
        return mvc.perform(con(hijo, peticion));
    }

    private ResultActions retirar(Sesion hijo, long hucha, String cuerpo) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas/{id}/retiradas", hucha), cuerpo)));
    }

    private ResultActions bloquear(Sesion hijo, long hucha, LocalDate hasta) throws Exception {
        return mvc.perform(con(hijo, json(put(fam(hijo) + "/huchas/{id}/bloqueo", hucha),
                "{\"hasta\":\"%s\"}".formatted(hasta))));
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("Europe/Madrid"));
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void unHijoCreaUnaHuchaYAhorraHastaLaMeta() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 100);
        String fecha = LocalDate.now(ZoneId.of("Europe/Madrid")).plusMonths(2).toString();

        String res = mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"),
                "{\"nombre\":\"Bici nueva\",\"meta\":80,\"fechaObjetivo\":\"%s\"}".formatted(fecha))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/cuentas/")))
                .andExpect(jsonPath("$.tipo").value("HUCHA"))
                .andExpect(jsonPath("$.meta").value(80))
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.progresoMeta").value(0))
                .andExpect(jsonPath("$.icono").value("hucha"))
                .andExpect(jsonPath("$.fechaObjetivo").value(fecha))
                .andReturn().getResponse().getContentAsString();
        long hucha = id(res, "$.id");

        aportar(lucia, hucha, 60, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("AHORRO"))
                .andExpect(jsonPath("$.concepto").value("Ahorro para «Bici nueva»"));
        aportar(lucia, hucha, 60, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        aportar(lucia, hucha, 40, null).andExpect(status().isCreated());
        assertThat(saldo(hucha)).isEqualTo(100);
        assertThat(saldo(monedero(hijo))).isZero();

        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha)))
                .andExpect(jsonPath("$.progresoMeta").value(1.0))
                .andExpect(jsonPath("$.interesGenerado").value(0));
        // El adulto ve la hucha y lo ahorrado esta semana en el resumen.
        mvc.perform(con(adulto, get(fam(adulto) + "/cuentas").param("tipo", "HUCHA")))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen")))
                .andExpect(jsonPath("$.hijos[0].saldoHuchas").value(100))
                .andExpect(jsonPath("$.hijos[0].ahorradoEstaSemana").value(100));
        // Un adulto no maneja las huchas del hijo.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/huchas/{id}/aportaciones", hucha), "{\"cantidad\":1}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void retirarYCerrarDevuelvenElDineroAlMonedero() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 50);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Videojuego\",\"meta\":200}");
        aportar(lucia, hucha, 50, null).andExpect(status().isCreated());

        retirar(lucia, hucha, "{\"cantidad\":20}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("RETIRADA_HUCHA"));
        retirar(lucia, hucha, "{\"cantidad\":31}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        assertThat(saldo(monedero(hijo))).isEqualTo(20);

        mvc.perform(con(lucia, delete(fam(lucia) + "/huchas/{id}", hucha))).andExpect(status().isNoContent());
        assertThat(saldo(monedero(hijo))).isEqualTo(50);
        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha))).andExpect(status().isNotFound());
        aportar(lucia, hucha, 1, null).andExpect(status().isNotFound());
    }

    @Test
    void unaHuchaBloqueadaSoloSeVaciaRenunciandoAlPremio() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META", "HUCHA_BLOQUEADA");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 30);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Patines\",\"meta\":100}");
        aportar(lucia, hucha, 30, null).andExpect(status().isCreated());
        bloquear(lucia, hucha, hoy().plusWeeks(4)).andExpect(status().isOk());

        retirar(lucia, hucha, "{\"cantidad\":10}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HUCHA_BLOQUEADA"));
        retirar(lucia, hucha, "{\"cantidad\":10,\"renunciarBonificacion\":true}").andExpect(status().isCreated());
        retirar(lucia, hucha, "{\"cantidad\":10}").andExpect(status().isCreated());
        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha)))
                .andExpect(jsonPath("$.bloqueadaHasta").doesNotExist())
                .andExpect(jsonPath("$.bonificacionPrometida").doesNotExist());
        // Renunciar no paga nada al llegar la fecha.
        assertThat(desbloqueos.liquidarFamilia(lucia.familiaId(), hoy().plusWeeks(5))).isZero();
    }

    @Test
    void elPremioPorEsperarSeFijaAlBloquearYSeCobraAlLlegarLaFecha() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 300);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Bici\",\"meta\":1000}");
        LocalDate hasta = hoy().plusWeeks(2).plusDays(3);

        // Sin la mecánica, no (es de la etapa 2).
        bloquear(lucia, hucha, hasta).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, hijo, "HUCHA_BLOQUEADA");
        // Vacía, ni menos de una semana, ni más de 26.
        bloquear(lucia, hucha, hasta).andExpect(status().isBadRequest());
        aportar(lucia, hucha, 200, null).andExpect(status().isCreated());
        bloquear(lucia, hucha, hoy().plusDays(6)).andExpect(status().isBadRequest());
        bloquear(lucia, hucha, hoy().plusWeeks(27)).andExpect(status().isBadRequest());

        // El adulto sube el premio al 5 % semanal: 200 × 500 × 2 semanas completas / 10000 = 20.
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"bloqueoPbSemanal\":500}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bloqueoPbSemanal").value(500));
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"bloqueoPbSemanal\":5000}")))
                .andExpect(status().isBadRequest());
        bloquear(lucia, hucha, hasta).andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueadaHasta").value(hasta.toString()))
                .andExpect(jsonPath("$.bonificacionPrometida").value(20));
        bloquear(lucia, hucha, hasta).andExpect(status().isOk()); // PUT: repetir no cambia nada
        bloquear(lucia, hucha, hasta.plusWeeks(1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HUCHA_BLOQUEADA"));

        // Lo que se aporta después no cambia el premio.
        aportar(lucia, hucha, 100, null).andExpect(status().isCreated());
        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha)))
                .andExpect(jsonPath("$.bonificacionPrometida").value(20));

        // Antes de la fecha no pasa nada; al llegar, cobra una sola vez, con experiencia y logro.
        assertThat(desbloqueos.liquidarFamilia(lucia.familiaId(), hasta.minusDays(1))).isZero();
        assertThat(desbloqueos.liquidarFamilia(lucia.familiaId(), hasta)).isEqualTo(1);
        assertThat(desbloqueos.liquidarFamilia(lucia.familiaId(), hasta)).isZero();
        assertThat(saldo(hucha)).isEqualTo(320);
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE cuenta_destino_id = ? AND tipo = 'BONIFICACION_BLOQUEO'")
                .param(hucha).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM evento_experiencia WHERE miembro_id = ? AND motivo = 'ESPERA_CUMPLIDA'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'ESPERA_CUMPLIDA'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);
        mvc.perform(con(lucia, get(fam(lucia) + "/cuentas/{id}", hucha)))
                .andExpect(jsonPath("$.bloqueadaHasta").doesNotExist());
        retirar(lucia, hucha, "{\"cantidad\":20}").andExpect(status().isCreated());
    }

    @Test
    void quienSacaSuDineroElMismoDiaDeLaFechaCobraElPremio() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META", "HUCHA_BLOQUEADA");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 500);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Consola\",\"meta\":1000}");
        aportar(lucia, hucha, 500, null).andExpect(status().isCreated());
        bloquear(lucia, hucha, hoy().plusWeeks(1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.bonificacionPrometida").value(5)); // 1 % de 500, una semana
        // Simula que la fecha ha llegado y la liquidación horaria aún no ha pasado.
        jdbc.sql("UPDATE cuenta SET bloqueada_hasta = ? WHERE id = ?").params(hoy(), hucha).update();
        mvc.perform(con(lucia, delete(fam(lucia) + "/huchas/{id}", hucha))).andExpect(status().isNoContent());
        assertThat(saldo(monedero(hijo))).isEqualTo(505);
    }

    @Test
    void reglasDeLasHuchas() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        long hermano = altaHijo(adulto, "Pablo", 2014, null);
        Sesion pablo = vincularHijo(adulto, hermano);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Bici\",\"meta\":100}");

        // Fecha pasada, meta 0 y sin nombre.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"nombre\":\"X\",\"meta\":10,\"fechaObjetivo\":\"2020-01-01\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"nombre\":\"X\",\"meta\":0}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"meta\":10}")))
                .andExpect(status().isBadRequest());

        // Un hermano no ve ni toca la hucha de otro.
        mvc.perform(con(pablo, get(fam(pablo) + "/cuentas/{id}", hucha))).andExpect(status().isNotFound());
        ingresar(adulto, hermano, 10);
        aportar(pablo, hucha, 5, null).andExpect(status().isNotFound());

        // Editar.
        mvc.perform(con(lucia, json(patch(fam(lucia) + "/huchas/{id}", hucha), "{\"nombre\":\"Bici roja\",\"meta\":120}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Bici roja"))
                .andExpect(jsonPath("$.meta").value(120));
        mvc.perform(con(lucia, json(patch(fam(lucia) + "/huchas/{id}", hucha), "{}"))).andExpect(status().isBadRequest());

        // Como mucho cinco abiertas.
        for (int i = 2; i <= ServicioHuchas.MAXIMO_ABIERTAS; i++) {
            crearHucha(lucia, "{\"nombre\":\"Hucha %d\",\"meta\":10}".formatted(i));
        }
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"nombre\":\"Otra\",\"meta\":10}")))
                .andExpect(status().isConflict());
    }

    @Test
    void laMismaIdempotencyKeyNoAportaDosVeces() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 50);
        long hucha = crearHucha(lucia, "{\"nombre\":\"Bici\",\"meta\":100}");
        aportar(lucia, hucha, 10, "ahorro-1").andExpect(status().isCreated());
        aportar(lucia, hucha, 10, "ahorro-1").andExpect(status().isCreated());
        assertThat(saldo(hucha)).isEqualTo(10);
    }
}
