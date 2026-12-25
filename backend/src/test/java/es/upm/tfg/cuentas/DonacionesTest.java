package es.upm.tfg.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Hucha solidaria: ahorrar para una causa, donar y que la familia duplique (V12). */
class DonacionesTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private ResultActions crearHucha(Sesion hijo, String cuerpo) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas"), cuerpo)));
    }

    private ResultActions aportar(Sesion hijo, long hucha, long cantidad) throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/huchas/{id}/aportaciones", hucha),
                "{\"cantidad\":%d}".formatted(cantidad))));
    }

    private ResultActions donar(Sesion hijo, long hucha, long cantidad, String clave) throws Exception {
        var peticion = json(post(fam(hijo) + "/huchas/{id}/donaciones", hucha), "{\"cantidad\":%d}".formatted(cantidad));
        if (clave != null) {
            peticion = peticion.header("Idempotency-Key", clave);
        }
        return mvc.perform(con(hijo, peticion));
    }

    private ResultActions entregar(Sesion adulto, long donacion, long aportacion) throws Exception {
        return mvc.perform(con(adulto, json(put(fam(adulto) + "/donaciones/{id}/entrega", donacion),
                "{\"aportacionFamiliaCentimos\":%d}".formatted(aportacion))));
    }

    private long saldo(long cuenta) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(cuenta).query(Long.class).single();
    }

    @Test
    void unHijoDonaYLaFamiliaPoneLoMismo() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 100);

        // Sin la mecánica, una hucha con causa no se puede crear (las normales, sí).
        crearHucha(lucia, "{\"nombre\":\"Para el comedor\",\"meta\":50,\"causa\":\"Comedor social\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        long normal = id(crearHucha(lucia, "{\"nombre\":\"Bici\",\"meta\":500}").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        activarMecanica(adulto, hijo, "HUCHA_SOLIDARIA");

        long hucha = id(crearHucha(lucia, "{\"nombre\":\"Para el comedor\",\"meta\":50,\"causa\":\"  Comedor social  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.causa").value("Comedor social"))
                .andExpect(jsonPath("$.icono").value("corazon"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        aportar(lucia, hucha, 50).andExpect(status().isCreated());
        aportar(lucia, normal, 10).andExpect(status().isCreated());

        // Desde una hucha normal no se dona.
        donar(lucia, normal, 10, null).andExpect(status().isConflict());

        long id = id(donar(lucia, hucha, 30, "d-1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.causa").value("Comedor social"))
                .andExpect(jsonPath("$.cantidad").value(30))
                .andExpect(jsonPath("$.importeCentimos").value(300))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.aportacionFamiliaCentimos").doesNotExist())
                .andReturn().getResponse().getContentAsString(), "$.id");
        // Repetir con la misma clave no dona dos veces.
        donar(lucia, hucha, 30, "d-1").andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id));
        assertThat(saldo(hucha)).isEqualTo(20);
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'PRIMERA_DONACION'")
                .param(hijo).query(Long.class).single()).isEqualTo(1);

        // Sin saldo suficiente.
        donar(lucia, hucha, 30, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));

        // El adulto la ve pendiente; el hijo no puede entregarla.
        mvc.perform(con(adulto, get(fam(adulto) + "/donaciones"))).andExpect(jsonPath("$", hasSize(1)));
        entregar(lucia, id, 0).andExpect(status().isForbidden());

        // La familia pone como mucho lo mismo que el hijo.
        entregar(adulto, id, 301).andExpect(status().isBadRequest());
        entregar(adulto, id, 300).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENTREGADA"))
                .andExpect(jsonPath("$.aportacionFamiliaCentimos").value(300));
        entregar(adulto, id, 300).andExpect(status().isConflict());

        mvc.perform(con(lucia, get(fam(lucia) + "/donaciones?estado=ENTREGADA")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].aportacionFamiliaCentimos").value(300));
        mvc.perform(con(lucia, get(fam(lucia) + "/donaciones"))).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void unaHuchaSolidariaBloqueadaNoSeDonaHastaSuFecha() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Pablo", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META", "HUCHA_SOLIDARIA", "HUCHA_BLOQUEADA");
        Sesion pablo = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 40);
        long hucha = id(crearHucha(pablo, "{\"nombre\":\"Refugio\",\"meta\":40,\"causa\":\"Refugio de animales\"}")
                .andReturn().getResponse().getContentAsString(), "$.id");
        aportar(pablo, hucha, 40).andExpect(status().isCreated());
        mvc.perform(con(pablo, json(put(fam(pablo) + "/huchas/{id}/bloqueo", hucha),
                "{\"hasta\":\"%s\"}".formatted(LocalDate.now(ZoneId.of("Europe/Madrid")).plusWeeks(1)))))
                .andExpect(status().isOk());

        donar(pablo, hucha, 10, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HUCHA_BLOQUEADA"));
    }

    @Test
    void elLibroSoloAdmiteDonacionesDesdeUnaHuchaConCausa() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        ingresar(adulto, hijo, 10);
        long monedero = jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
        long banco = jdbc.sql("SELECT id FROM cuenta WHERE familia_id = ? AND tipo = 'BANCO'").param(adulto.familiaId())
                .query(Long.class).single();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.sql("""
                INSERT INTO movimiento (familia_id, cuenta_origen_id, cuenta_destino_id, cantidad, tipo, concepto)
                VALUES (?, ?, ?, 5, 'DONACION', 'Trampa')""").params(adulto.familiaId(), monedero, banco).update())
                .hasMessageContaining("no puede ir de MONEDERO a BANCO");
    }
}
