package es.upm.tfg.app.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PilaBellotasTest {

    @Test
    public void dibujaUnaBellotaPorBellotaHastaQuinceYNuncaNegativas() {
        assertEquals(0, PilaBellotas.visibles(-3));
        assertEquals(0, PilaBellotas.visibles(0));
        assertEquals(7, PilaBellotas.visibles(7));
        assertEquals(15, PilaBellotas.visibles(15));
        assertEquals(15, PilaBellotas.visibles(200));
    }

    @Test
    public void lasBellotasSeApilanEnPiramideDeCincoAUna() {
        assertArrayEquals(new int[] {0, 0}, PilaBellotas.posicion(0));
        assertArrayEquals(new int[] {0, 4}, PilaBellotas.posicion(4));
        assertArrayEquals(new int[] {1, 0}, PilaBellotas.posicion(5));
        assertArrayEquals(new int[] {2, 2}, PilaBellotas.posicion(11));
        assertArrayEquals(new int[] {4, 0}, PilaBellotas.posicion(14));
    }
}
