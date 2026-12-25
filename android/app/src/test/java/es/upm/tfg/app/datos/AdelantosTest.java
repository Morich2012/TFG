package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AdelantosTest {

    @Test
    public void lasMismasCuentasQueElServidor() {
        assertEquals(10, Adelantos.maximo(20));
        assertEquals(0, Adelantos.maximo(1));
        assertEquals(1, Adelantos.comision(10));
        assertEquals(1, Adelantos.comision(3));
        assertEquals(3, Adelantos.comision(25));
        assertEquals(9, Adelantos.pagaQueQueda(20, 10));
    }
}
