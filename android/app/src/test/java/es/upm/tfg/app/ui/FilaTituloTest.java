package es.upm.tfg.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FilaTituloTest {

    private static final int ANCHO = 300;
    private static final int SEPARACION = 12;

    @Test
    public void siCabenVanEnLaMismaLinea() {
        assertFalse(FilaTitulo.apilar(150, 100, ANCHO, SEPARACION));
        assertFalse(FilaTitulo.apilar(188, 100, ANCHO, SEPARACION));   // justo: 188 + 12 + 100 = 300
    }

    @Test
    public void conCifraCortaElTituloSeParteEnLineas() {
        // «Ocio y actividades» largo con «0 de 10»: la cifra (≤ 40 %) se queda a la derecha.
        assertFalse(FilaTitulo.apilar(280, 120, ANCHO, SEPARACION));
    }

    @Test
    public void conCifraLargaLaCifraBajaDebajo() {
        // «0 monedas de 10 monedas» con letra grande: más del 40 % del ancho.
        assertTrue(FilaTitulo.apilar(200, 121, ANCHO, SEPARACION));
        assertTrue(FilaTitulo.apilar(50, 290, ANCHO, SEPARACION));
    }
}
