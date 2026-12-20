package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import es.upm.tfg.app.R;

public class ArdillaTest {

    @Test
    public void cadaEtapaTieneSuDibujo() {
        assertEquals(R.drawable.ardilla_1, Ardilla.dibujo(1));
        assertEquals(R.drawable.ardilla_3, Ardilla.dibujo(3));
        assertEquals(R.drawable.ardilla_5, Ardilla.dibujo(5));
    }

    @Test
    public void sinEtapaOFueraDeRangoSeAjusta() {
        assertEquals(R.drawable.ardilla_1, Ardilla.dibujo(null));
        assertEquals(R.drawable.ardilla_1, Ardilla.dibujo(0));
        assertEquals(R.drawable.ardilla_5, Ardilla.dibujo(9));
    }
}
