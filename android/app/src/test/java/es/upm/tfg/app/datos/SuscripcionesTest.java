package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SuscripcionesTest {

    @Test
    public void unGastoPequenoSumaMucho() {
        assertEquals(22, Suscripciones.alMes(5));
        assertEquals(260, Suscripciones.alAnio(5));
        assertEquals(4, Suscripciones.alMes(1));
    }
}
