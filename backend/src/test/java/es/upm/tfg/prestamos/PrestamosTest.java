package es.upm.tfg.prestamos;

import static org.assertj.core.api.Assertions.assertThat;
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

/** Préstamos entre hermanos (V20). */
class PrestamosTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioPrestamos prestamos;

    private static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("Europe/Madrid"));
    }

    private ResultActions pedir(Sesion hijo, long prestamista, long cantidad, long intereses, LocalDate fecha)
            throws Exception {
        return mvc.perform(con(hijo, json(post(fam(hijo) + "/prestamos"),
                "{\"prestamistaId\":%d,\"cantidad\":%d,\"intereses\":%d,\"fechaDevolucion\":\"%s\",\"motivo\":\"Cromos\"}"
                        .formatted(prestamista, cantidad, intereses, fecha))));
    }

    private ResultActions estado(Sesion s, long id, String estado) throws Exception {
        return mvc.perform(con(s, json(put(fam(s) + "/prestamos/{id}/estado", id), "{\"estado\":\"%s\"}".formatted(estado))));
    }

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void pedirAceptarAprobarYDevolverSoloEnLaFecha() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2012, null);
        long p = altaHijo(adulto, "Pablo", 2014, null);
        Sesion lucia = vincularHijo(adulto, l);
        Sesion pablo = vincularHijo(adulto, p);
        ingresar(adulto, l, 50);
        ingresar(adulto, p, 5);

        pedir(pablo, l, 20, 2, hoy().plusDays(7)).andExpect(status().isForbidden());
        activarMecanica(adulto, p, "PRESTAMOS");
        pedir(pablo, l, 20, 2, hoy().plusDays(7)).andExpect(status().isConflict());
        activarMecanica(adulto, l, "PRESTAMOS");
        pedir(pablo, l, 20, 11, hoy().plusDays(7)).andExpect(status().isBadRequest());
        pedir(pablo, l, 20, 2, hoy()).andExpect(status().isBadRequest());
        pedir(pablo, p, 20, 2, hoy().plusDays(7)).andExpect(status().isBadRequest());
        long id = id(pedir(pablo, l, 20, 2, hoy().plusDays(7)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.aDevolver").value(22)).andExpect(jsonPath("$.estado").value("PROPUESTO"))
                .andReturn().getResponse().getContentAsString(), "$.id");

        // Solo Lucía acepta y solo un adulto aprueba.
        estado(pablo, id, "ACEPTADO").andExpect(status().isForbidden());
        estado(adulto, id, "ACTIVO").andExpect(status().isConflict());
        estado(lucia, id, "ACEPTADO").andExpect(status().isOk());
        estado(lucia, id, "ACTIVO").andExpect(status().isForbidden());
        estado(adulto, id, "ACTIVO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACTIVO"));
        assertThat(monedero(l)).isEqualTo(30);
        assertThat(monedero(p)).isEqualTo(25);
        mvc.perform(con(lucia, get(fam(lucia) + "/prestamos"))).andExpect(jsonPath("$.length()").value(1));
        estado(pablo, id, "CANCELADO").andExpect(status().isConflict());

        // Antes de la fecha no pasa nada; Pablo gasta y en la fecha no le llega: VENCIDO.
        long familia = adulto.familiaId();
        assertThat(prestamos.cobrarFamilia(familia, hoy().plusDays(6))).isZero();
        activarMecanica(adulto, p, "TRANSFERENCIAS");
        mvc.perform(con(pablo, json(post(fam(pablo) + "/transferencias"),
                "{\"destinatarioId\":%d,\"cantidad\":10,\"concepto\":\"Regalo\"}".formatted(l)))).andExpect(status().isCreated());
        assertThat(prestamos.cobrarFamilia(familia, hoy().plusDays(7))).isZero();
        assertThat(jdbc.sql("SELECT estado FROM prestamo WHERE id = ?").param(id).query(String.class).single())
                .isEqualTo("VENCIDO");
        // Le vuelve a llegar: se cobra, pero ya no a tiempo (sin logro).
        ingresar(adulto, p, 10);
        assertThat(prestamos.cobrarFamilia(familia, hoy().plusDays(8))).isEqualTo(1);
        assertThat(monedero(p)).isEqualTo(3);
        assertThat(monedero(l)).isEqualTo(62);
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'BUEN_PAGADOR'")
                .param(p).query(Long.class).single()).isZero();
    }

    @Test
    void devolverAntesDaElLogroYRechazarNoMueveDinero() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2012, null);
        long p = altaHijo(adulto, "Pablo", 2014, null);
        Sesion lucia = vincularHijo(adulto, l);
        Sesion pablo = vincularHijo(adulto, p);
        activarMecanica(adulto, l, "PRESTAMOS");
        activarMecanica(adulto, p, "PRESTAMOS");
        ingresar(adulto, l, 40);

        long rechazado = id(pedir(pablo, l, 10, 0, hoy().plusDays(3)).andReturn().getResponse().getContentAsString(), "$.id");
        estado(lucia, rechazado, "RECHAZADO").andExpect(status().isOk());
        estado(adulto, rechazado, "ACTIVO").andExpect(status().isConflict());

        long id = id(pedir(pablo, l, 10, 1, hoy().plusDays(3)).andReturn().getResponse().getContentAsString(), "$.id");
        estado(lucia, id, "ACEPTADO").andExpect(status().isOk());
        estado(adulto, id, "ACTIVO").andExpect(status().isOk());
        estado(pablo, id, "DEVUELTO").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        ingresar(adulto, p, 1);
        estado(pablo, id, "DEVUELTO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("DEVUELTO"));
        assertThat(monedero(l)).isEqualTo(41);
        assertThat(monedero(p)).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'BUEN_PAGADOR'")
                .param(p).query(Long.class).single()).isEqualTo(1);
    }
}
