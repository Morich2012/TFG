package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class ArbolTest {

    @Test
    public void crece_de_diez_en_diez() {
        assertEquals(1, Arbol.etapa(0));
        assertEquals(1, Arbol.etapa(9));
        assertEquals(2, Arbol.etapa(10));
        assertEquals(4, Arbol.etapa(31));
        assertEquals(20, Arbol.etapa(190));
        assertEquals(20, Arbol.etapa(5000));
    }

    @Test
    public void un_saldo_negativo_es_la_primera_etapa() {
        assertEquals(1, Arbol.etapa(-5));
        assertEquals(10, Arbol.falta(-5));
    }

    @Test
    public void dice_cuanto_falta_para_crecer() {
        assertEquals(10, Arbol.falta(0));
        assertEquals(9, Arbol.falta(31));
        assertEquals(1, Arbol.falta(189));
        assertEquals(0, Arbol.falta(190));
    }

    @Test
    public void cada_etapa_tiene_su_dibujo() {
        for (int e = 1; e < Arbol.ETAPAS; e++) {
            assertNotEquals(Arbol.dibujo(e), Arbol.dibujo(e + 1));
        }
        assertEquals(Arbol.dibujo(20), Arbol.dibujo(99));
    }
}
