package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LanzaBellotasTest {

    @Test
    public void vuelaUnaBellotaPorCadaUnaDeRecompensaHastaSeis() {
        assertEquals(1, LanzaBellotas.visibles(0));
        assertEquals(1, LanzaBellotas.visibles(1));
        assertEquals(5, LanzaBellotas.visibles(5));
        assertEquals(LanzaBellotas.MAXIMO_VISIBLE, LanzaBellotas.visibles(250));
    }
}
