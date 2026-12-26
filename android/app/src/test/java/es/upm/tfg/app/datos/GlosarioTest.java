package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import es.upm.tfg.app.datos.Glosario.Coincidencia;
import es.upm.tfg.app.datos.Glosario.Termino;

public class GlosarioTest {

    @Test
    public void laFormaMasLargaGanaYNoSeSolapan() {
        List<Coincidencia> c = Glosario.buscar("Con interés compuesto ganas más que con el interés simple.");
        assertEquals(2, c.size());
        assertEquals(Termino.INTERES_COMPUESTO, c.get(0).termino);
        assertEquals("interés compuesto", "Con interés compuesto ganas".substring(c.get(0).inicio, c.get(0).fin));
        assertEquals(Termino.INTERES_SIMPLE, c.get(1).termino);
    }

    @Test
    public void soloLaPrimeraVezYEnOrden() {
        String t = "Los intereses del préstamo: si el préstamo vence, los intereses se cobran igual.";
        List<Coincidencia> c = Glosario.buscar(t);
        assertEquals(Termino.INTERES, c.get(0).termino);
        assertEquals("intereses", t.substring(c.get(0).inicio, c.get(0).fin));
        assertEquals(Termino.PRESTAMO, c.get(1).termino);
        assertEquals(2, c.size());
    }

    @Test
    public void palabrasEnterasSinMayusculasNiTildes() {
        assertEquals(Termino.INFLACION, Glosario.buscar("La INFLACION sube los precios").get(0).termino);
        assertEquals(Termino.COMISION, Glosario.buscar("con una comisión del 10 %").get(0).termino);
        // «paga» como verbo no es la paga semanal; «interesante» no es «interés».
        assertTrue(Glosario.buscar("Si nadie paga, es interesante").isEmpty());
        assertEquals(Termino.PAGA, Glosario.buscar("El lunes llega tu paga").get(0).termino);
    }

    @Test
    public void textoVacio() {
        assertTrue(Glosario.buscar(null).isEmpty());
        assertTrue(Glosario.buscar("").isEmpty());
    }
}
