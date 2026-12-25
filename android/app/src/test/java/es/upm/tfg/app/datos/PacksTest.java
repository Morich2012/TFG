package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PacksTest {

    @Test
    public void precioPorUnidadYAhorro() {
        assertEquals("2,4", Packs.unitario(12, 5));
        assertEquals("3", Packs.unitario(9, 3));
        assertEquals("2,67", Packs.unitario(8, 3));
        assertEquals(3, Packs.ahorro(3, 5, 12));
        assertEquals(-2, Packs.ahorro(2, 5, 12));
        assertEquals("B", Packs.masBarata(1, 3, 5, 12));
        assertEquals("A", Packs.masBarata(1, 2, 5, 12));
    }
}
