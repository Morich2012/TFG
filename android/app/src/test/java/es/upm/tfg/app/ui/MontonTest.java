package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MontonTest {

    @Test
    public void al_principio_cada_bellota_cambia_el_dibujo() {
        for (int saldo = 0; saldo <= 6; saldo++) {
            assertEquals(saldo + 1, Monton.etapa(saldo));
        }
    }

    @Test
    public void despues_los_rangos_se_alargan() {
        assertEquals(7, Monton.etapa(7));
        assertEquals(8, Monton.etapa(8));
        assertEquals(14, Monton.etapa(29));
        assertEquals(15, Monton.etapa(30));
        assertEquals(21, Monton.etapa(79));
        assertEquals(22, Monton.etapa(80));
        assertEquals(22, Monton.etapa(5000));
    }

    @Test
    public void un_saldo_negativo_es_el_monedero_vacio() {
        assertEquals(1, Monton.etapa(-5));
    }

    @Test
    public void los_umbrales_crecen_y_cada_etapa_tiene_su_dibujo() {
        for (int e = 1; e < Monton.ETAPAS; e++) {
            assertTrue(Monton.UMBRALES[e] > Monton.UMBRALES[e - 1]);
            assertNotEquals(Monton.dibujo(e), Monton.dibujo(e + 1));
        }
        assertEquals(Monton.dibujo(Monton.ETAPAS), Monton.dibujo(99));
    }
}
