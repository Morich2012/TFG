package es.upm.tfg.progreso;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/** Personalización (RF-42): adornos que se ganan por nivel o por logro y se equipan (V22). */
class PersonalizacionTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    @Test
    void seEquipaLoGanadoYNoLoBloqueado() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        String adornos = fam(lucia) + "/miembros/" + hijo + "/adornos";
        String apariencia = fam(lucia) + "/miembros/" + hijo + "/apariencia";

        // Nivel 1: el color Cielo sí, la Menta (nivel 2) y la Bombilla (logro Mente curiosa) no.
        mvc.perform(con(lucia, get(adornos))).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo == 'COLOR_CIELO')].desbloqueado").value(true))
                .andExpect(jsonPath("$[?(@.codigo == 'COLOR_MENTA')].desbloqueado").value(false))
                .andExpect(jsonPath("$[?(@.codigo == 'COLOR_MENTA')].nivelMinimo").value(2))
                .andExpect(jsonPath("$[?(@.codigo == 'EMBLEMA_BOMBILLA')].logro").value("Mente curiosa"))
                .andExpect(jsonPath("$[?(@.codigo == 'EMBLEMA_BOMBILLA')].desbloqueado").value(false));

        mvc.perform(con(lucia, json(put(apariencia), "{\"color\":\"COLOR_MENTA\"}")))
                .andExpect(status().isConflict());
        mvc.perform(con(lucia, json(put(apariencia), "{\"color\":\"MARCO_MADERA\"}")))
                .andExpect(status().isBadRequest());

        // Con el logro, la bombilla ya se puede poner.
        jdbc.sql("INSERT INTO logro_miembro (miembro_id, logro_codigo) VALUES (?, 'MENTE_CURIOSA')").param(hijo)
                .update();
        mvc.perform(con(lucia, json(put(apariencia),
                        "{\"color\":\"COLOR_CIELO\",\"titulo\":\"TITULO_CURIOSO\",\"emblema\":\"EMBLEMA_BOMBILLA\"}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emblema").value("EMBLEMA_BOMBILLA"));
        mvc.perform(con(lucia, get(adornos)))
                .andExpect(jsonPath("$[?(@.codigo == 'EMBLEMA_BOMBILLA')].equipado").value(true))
                .andExpect(jsonPath("$[?(@.codigo == 'MARCO_MADERA')].equipado").value(false));

        // Los adultos lo ven en la lista de miembros.
        mvc.perform(con(adulto, get(fam(adulto) + "/miembros")))
                .andExpect(jsonPath("$[?(@.id == " + hijo + ")].apariencia.titulo").value("TITULO_CURIOSO"));

        // Quitarlo todo.
        mvc.perform(con(adulto, json(put(apariencia), "{}"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").doesNotExist());
    }

    @Test
    void unHermanoNoVeLosAdornosDelOtro() throws Exception {
        Sesion adulto = registrarFamilia();
        long lucia = altaHijo(adulto, "Lucía", 2016, null);
        long pablo = altaHijo(adulto, "Pablo", 2014, null);
        Sesion sesionPablo = vincularHijo(adulto, pablo);
        mvc.perform(con(sesionPablo, get(fam(sesionPablo) + "/miembros/" + lucia + "/adornos")))
                .andExpect(status().isNotFound());
        mvc.perform(con(sesionPablo, json(put(fam(sesionPablo) + "/miembros/" + lucia + "/apariencia"), "{}")))
                .andExpect(status().isNotFound());
    }
}
