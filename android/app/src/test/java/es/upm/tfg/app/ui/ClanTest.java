package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import es.upm.tfg.app.datos.Dto;

/** Lo que la pantalla del Clan calcula sin servidor: lo lleno del tarro y las reacciones de cada mensaje. */
public class ClanTest {

    private static Dto.Megahucha megahucha(long saldo, long meta, String llenaEn) {
        Dto.Megahucha m = new Dto.Megahucha();
        m.existe = true;
        m.saldo = saldo;
        m.meta = meta;
        m.llenaEn = llenaEn;
        return m;
    }

    @Test
    public void elTarroSeLlenaSegunLoQueHayYNoPasaDeCien() {
        assertEquals(0, megahucha(0, 60, null).porcentaje());
        assertEquals(41, megahucha(25, 60, null).porcentaje());
        assertEquals(100, megahucha(70, 60, "2026-12-28T18:26:36Z").porcentaje());
        assertEquals(0, megahucha(10, 0, null).porcentaje());
        assertFalse(megahucha(25, 60, null).llena());
        assertTrue(megahucha(60, 60, "2026-12-28T18:26:36Z").llena());
    }

    @Test
    public void unaReaccionSinVotosCuentaCero() {
        Dto.MensajeMuro m = new Dto.MensajeMuro();
        m.reacciones.put("CORAZON", 2);
        assertEquals(2, m.reacciones("CORAZON"));
        assertEquals(0, m.reacciones("RISA"));
        m.reacciones = null;
        assertEquals(0, m.reacciones("CORAZON"));
    }

    @Test
    public void hayCuatroReaccionesFijas() {
        assertEquals(4, AdaptadorMuro.EMOJIS.length);
    }
}
