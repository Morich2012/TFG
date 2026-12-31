package es.upm.tfg.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/** El Clan: muro de la familia y megahucha común (V25). */
class ClanTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ServicioMuro muro;

    private long monedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void todosEscribenYReaccionanYUnAdultoBorraCualquierMensaje() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2014, null);
        long p = altaHijo(adulto, "Pablo", 2016, null);
        Sesion lucia = vincularHijo(adulto, l);
        Sesion pablo = vincularHijo(adulto, p);

        String escrito = mvc.perform(con(lucia, json(post(fam(lucia) + "/muro"), "{\"texto\":\"  ¡He llegado a mi meta!  \"}")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("MENSAJE"))
                .andExpect(jsonPath("$.texto").value("¡He llegado a mi meta!"))
                .andExpect(jsonPath("$.autorNombre").value("Lucía")).andExpect(jsonPath("$.puedoBorrar").value(true))
                .andReturn().getResponse().getContentAsString();
        long mensaje = id(escrito, "$.id");
        mvc.perform(con(pablo, json(post(fam(pablo) + "/muro"), "{\"texto\":\"" + "a".repeat(141) + "\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(pablo, json(post(fam(pablo) + "/muro"), "{\"texto\":\"   \"}")))
                .andExpect(status().isBadRequest());

        // Pablo reacciona (y cambia de emoji); no puede reaccionar en nombre de otro ni borrar lo de Lucía.
        mvc.perform(con(pablo, json(put(fam(pablo) + "/muro/{m}/reacciones/{p}", mensaje, p), "{\"emoji\":\"APLAUSO\"}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reacciones.APLAUSO").value(1))
                .andExpect(jsonPath("$.miReaccion").value("APLAUSO")).andExpect(jsonPath("$.puedoBorrar").value(false));
        mvc.perform(con(pablo, json(put(fam(pablo) + "/muro/{m}/reacciones/{p}", mensaje, p), "{\"emoji\":\"CORAZON\"}")))
                .andExpect(jsonPath("$.reacciones.CORAZON").value(1)).andExpect(jsonPath("$.reacciones.APLAUSO").doesNotExist());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/muro/{m}/reacciones/{p}", mensaje, adulto.miembroId()),
                "{\"emoji\":\"CORAZON\"}"))).andExpect(jsonPath("$.reacciones.CORAZON").value(2));
        mvc.perform(con(pablo, json(put(fam(pablo) + "/muro/{m}/reacciones/{l}", mensaje, l), "{\"emoji\":\"RISA\"}")))
                .andExpect(status().isNotFound());
        mvc.perform(con(pablo, json(put(fam(pablo) + "/muro/{m}/reacciones/{p}", mensaje, p), "{\"emoji\":\"CACA\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(con(pablo, delete(fam(pablo) + "/muro/{m}/reacciones/{p}", mensaje, p)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reacciones.CORAZON").value(1))
                .andExpect(jsonPath("$.miReaccion").doesNotExist());
        mvc.perform(con(pablo, delete(fam(pablo) + "/muro/{m}", mensaje))).andExpect(status().isForbidden());

        // Lo ve toda la familia; otra familia no.
        mvc.perform(con(adulto, get(fam(adulto) + "/muro"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(mensaje)).andExpect(jsonPath("$[0].puedoBorrar").value(true));
        Sesion otra = registrarFamilia();
        mvc.perform(con(otra, get(fam(otra) + "/muro"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(con(otra, delete(fam(otra) + "/muro/{m}", mensaje))).andExpect(status().isNotFound());

        mvc.perform(con(adulto, delete(fam(adulto) + "/muro/{m}", mensaje))).andExpect(status().isNoContent());
        mvc.perform(con(lucia, get(fam(lucia) + "/muro"))).andExpect(jsonPath("$[?(@.tipo == 'MENSAJE')]").isEmpty());
    }

    @Test
    void unLogroSaleSoloEnElMuroYLoAntiguoSeBorra() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2014, null);
        Sesion lucia = vincularHijo(adulto, l);
        jdbc.sql("INSERT INTO logro_miembro (miembro_id, logro_codigo) VALUES (?, 'EN_EQUIPO')").param(l).update();
        mvc.perform(con(lucia, get(fam(lucia) + "/muro"))).andExpect(jsonPath("$[0].tipo").value("LOGRO"))
                .andExpect(jsonPath("$[0].logroNombre").value("En equipo"))
                .andExpect(jsonPath("$[0].autorId").value(l)).andExpect(jsonPath("$[0].puedoBorrar").value(false));

        jdbc.sql("UPDATE mensaje_muro SET creado_en = now() - interval '91 days' WHERE autor_id = ?").param(l).update();
        mvc.perform(con(lucia, get(fam(lucia) + "/muro"))).andExpect(jsonPath("$.length()").value(0));
        assertThat(muro.borrarAntiguos()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void entreTodosLlenanLaMegahuchaYUnAdultoLaUsa() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2014, null);
        long p = altaHijo(adulto, "Pablo", 2016, null);
        Sesion lucia = vincularHijo(adulto, l);
        Sesion pablo = vincularHijo(adulto, p);
        ingresar(adulto, l, 30);
        ingresar(adulto, p, 30);

        mvc.perform(con(lucia, get(fam(lucia) + "/megahucha"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(false));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/megahucha/aportaciones"), "{\"cantidad\":5}")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        mvc.perform(con(lucia, json(put(fam(lucia) + "/megahucha"), "{\"nombre\":\"Parque\",\"meta\":40}")))
                .andExpect(status().isForbidden());
        mvc.perform(con(adulto, json(put(fam(adulto) + "/megahucha"), "{\"nombre\":\"Excursión al parque\",\"meta\":40}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.existe").value(true))
                .andExpect(jsonPath("$.saldo").value(0)).andExpect(jsonPath("$.meta").value(40));
        // La cuenta de la megahucha no sale entre las de la familia.
        mvc.perform(con(adulto, get(fam(adulto) + "/cuentas"))).andExpect(jsonPath("$[?(@.tipo == 'MEGAHUCHA')]").isEmpty());

        mvc.perform(con(lucia, json(post(fam(lucia) + "/megahucha/aportaciones"), "{\"cantidad\":31}")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        // El adulto pone bellotas nuevas del banco, respaldadas por su dinero (V28).
        mvc.perform(con(adulto, json(post(fam(adulto) + "/megahucha/aportaciones"), "{\"cantidad\":1}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(1))
                .andExpect(jsonPath("$.aportaciones[0].respaldada").value(true));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/megahucha/aportaciones"), "{\"cantidad\":25}"))
                .header("Idempotency-Key", "mega-1")).andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(26));
        // Repetir con la misma clave no aporta otra vez.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/megahucha/aportaciones"), "{\"cantidad\":25}"))
                .header("Idempotency-Key", "mega-1")).andExpect(jsonPath("$.saldo").value(26));
        assertThat(monedero(l)).isEqualTo(5);
        // Bajar la meta por debajo de lo que hay no vale.
        mvc.perform(con(adulto, json(put(fam(adulto) + "/megahucha"), "{\"nombre\":\"Parque\",\"meta\":25}")))
                .andExpect(status().isBadRequest());

        mvc.perform(con(pablo, json(post(fam(pablo) + "/megahucha/aportaciones"), "{\"cantidad\":20}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(46))
                .andExpect(jsonPath("$.llenaEn").isNotEmpty())
                .andExpect(jsonPath("$.aportaciones[0].nombre").value("Lucía"))
                .andExpect(jsonPath("$.aportaciones[0].total").value(25))
                .andExpect(jsonPath("$.aportaciones[0].respaldada").value(false))
                .andExpect(jsonPath("$.aportaciones[1].total").value(20))
                .andExpect(jsonPath("$.aportaciones[2].total").value(1));
        for (long hijo : new long[] {l, p}) {
            assertThat(jdbc.sql("SELECT count(*) FROM logro_miembro WHERE miembro_id = ? AND logro_codigo = 'EN_EQUIPO'")
                    .param(hijo).query(Long.class).single()).isEqualTo(1);
        }
        mvc.perform(con(pablo, json(post(fam(pablo) + "/megahucha/aportaciones"), "{\"cantidad\":1}")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        // En el muro: las dos aportaciones, la megahucha llena y los logros.
        mvc.perform(con(adulto, get(fam(adulto) + "/muro")))
                .andExpect(jsonPath("$[?(@.tipo == 'APORTACION')].cantidad").value(org.hamcrest.Matchers.containsInAnyOrder(1, 25, 20)))
                .andExpect(jsonPath("$[?(@.tipo == 'MEGAHUCHA_LLENA')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.tipo == 'LOGRO' && @.logroCodigo == 'EN_EQUIPO')].autorId")
                        .value(org.hamcrest.Matchers.containsInAnyOrder((int) l, (int) p)));

        mvc.perform(con(lucia, post(fam(lucia) + "/megahucha/usos"))).andExpect(status().isForbidden());
        mvc.perform(con(adulto, post(fam(adulto) + "/megahucha/usos"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(false));
        assertThat(jdbc.sql("SELECT count(*) FROM movimiento WHERE familia_id = ? AND tipo = 'USO_COMUN' AND cantidad = 46")
                .param(adulto.familiaId()).query(Long.class).single()).isEqualTo(1);
        // Se puede empezar otra.
        mvc.perform(con(adulto, json(put(fam(adulto) + "/megahucha"), "{\"nombre\":\"Cine\",\"meta\":20}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.aportaciones.length()").value(0));
    }

    @Test
    void conLaBajaSeBorraLoQueEscribio() throws Exception {
        Sesion adulto = registrarFamilia();
        long l = altaHijo(adulto, "Lucía", 2014, null);
        Sesion lucia = vincularHijo(adulto, l);
        mvc.perform(con(lucia, json(post(fam(lucia) + "/muro"), "{\"texto\":\"¡Hola!\"}"))).andExpect(status().isCreated());
        mvc.perform(con(adulto, delete(fam(adulto) + "/miembros/{id}", l))).andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT count(*) FROM mensaje_muro WHERE autor_id = ?").param(l).query(Long.class).single())
                .isZero();
    }
}
