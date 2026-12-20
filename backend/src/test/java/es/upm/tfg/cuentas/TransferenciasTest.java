package es.upm.tfg.cuentas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Transferencias entre hermanos por la API (RF-13). */
class TransferenciasTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private ResultActions transferir(Sesion hijo, long destinatario, long cantidad, String concepto, String clave)
            throws Exception {
        var peticion = json(post(fam(hijo) + "/transferencias"),
                "{\"destinatarioId\":%d,\"cantidad\":%d,\"concepto\":\"%s\"}".formatted(destinatario, cantidad, concepto));
        if (clave != null) {
            peticion = peticion.header("Idempotency-Key", clave);
        }
        return mvc.perform(con(hijo, peticion));
    }

    private long saldoMonedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void unHijoEnviaMonedasAUnHermano() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2014, null);
        long pablo = altaHijo(adulto, "Pablo", 2016, null);
        Sesion sLucia = vincularHijo(adulto, lucia);
        Sesion sPablo = vincularHijo(adulto, pablo);
        ingresar(adulto, lucia, 50);

        // Es de la etapa 2: sin la mecánica, no.
        transferir(sLucia, pablo, 10, "Mitad del regalo de mamá", null).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MECANICA_BLOQUEADA"));
        activarMecanica(adulto, lucia, "TRANSFERENCIAS");

        transferir(sLucia, pablo, 20, "Mitad del regalo de mamá", "t-1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.cantidad").value(20))
                .andExpect(jsonPath("$.concepto").value("Mitad del regalo de mamá"));
        // Repetir con la misma clave no envía dos veces.
        transferir(sLucia, pablo, 20, "Mitad del regalo de mamá", "t-1").andExpect(status().isCreated());
        assertThat(saldoMonedero(lucia)).isEqualTo(30);
        assertThat(saldoMonedero(pablo)).isEqualTo(20);

        // Los dos lo ven en su historial; transferir no da experiencia.
        long monederoPablo = jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(pablo)
                .query(Long.class).single();
        mvc.perform(con(sPablo, get(fam(sPablo) + "/cuentas/{id}/movimientos", monederoPablo)))
                .andExpect(jsonPath("$.contenido[0].tipo").value("TRANSFERENCIA"));
        assertThat(jdbc.sql("SELECT count(*) FROM evento_experiencia WHERE miembro_id = ?").param(lucia)
                .query(Long.class).single()).isZero();

        // Sin saldo suficiente.
        transferir(sLucia, pablo, 31, "Todo", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
    }

    @Test
    void soloAUnHermanoDeLaFamilia() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2014, null);
        activarMecanica(adulto, lucia, "TRANSFERENCIAS");
        Sesion sLucia = vincularHijo(adulto, lucia);
        ingresar(adulto, lucia, 50);
        Sesion otra = registrarFamilia();
        long ajeno = altaHijo(otra, "Ajeno", 2014, null);

        transferir(sLucia, lucia, 5, "A mí", null).andExpect(status().isBadRequest());
        transferir(sLucia, adulto.miembroId(), 5, "A papá", null).andExpect(status().isBadRequest());
        transferir(sLucia, ajeno, 5, "Fuera", null).andExpect(status().isBadRequest());
        transferir(sLucia, 999_999, 5, "Nadie", null).andExpect(status().isBadRequest());
        transferir(sLucia, ajeno, 0, "Cero", null).andExpect(status().isBadRequest());
        mvc.perform(con(sLucia, json(post(fam(sLucia) + "/transferencias"), "{\"destinatarioId\":1,\"cantidad\":5}")))
                .andExpect(status().isBadRequest());
        // Los adultos no transfieren (usan los ajustes manuales).
        mvc.perform(con(adulto, json(post(fam(adulto) + "/transferencias"),
                "{\"destinatarioId\":%d,\"cantidad\":5,\"concepto\":\"x\"}".formatted(lucia))))
                .andExpect(status().isForbidden());
        // Un hermano dado de baja ya no recibe.
        long pablo = altaHijo(adulto, "Pablo", 2016, null);
        mvc.perform(con(adulto, delete(fam(adulto) + "/miembros/{id}", pablo))).andExpect(status().isNoContent());
        transferir(sLucia, pablo, 5, "Adiós", null).andExpect(status().isBadRequest());
        assertThat(saldoMonedero(lucia)).isEqualTo(50);
    }
}
