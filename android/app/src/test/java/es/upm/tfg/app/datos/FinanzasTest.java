package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Las explicaciones de la app usan las mismas reglas que el servidor. */
public class FinanzasTest {

    @Test
    public void elInteresRedondeaHaciaAbajoComoElServidor() {
        assertEquals(3, Finanzas.interes(150, 200));
        assertEquals(0, Finanzas.interes(49, 200));
    }

    @Test
    public void simpleFrenteACompuesto() {
        // 1000 monedas al 10 %: simple suma siempre 100; compuesto, cada vez más.
        assertEquals(1300, Finanzas.saldoTras(1000, 0, 1000, false, 3));
        assertEquals(1331, Finanzas.saldoTras(1000, 0, 1000, true, 3));
        // En simple, los intereses ya cobrados no generan interés.
        assertEquals(1200, Finanzas.saldoTras(1100, 100, 1000, false, 1));
    }

    @Test
    public void periodosHastaLaMeta() {
        assertEquals(0, Finanzas.periodosHastaMeta(100, 0, 100, 200, false));
        assertEquals(5, Finanzas.periodosHastaMeta(100, 0, 110, 200, false));   // +2 cada semana
        assertEquals(-1, Finanzas.periodosHastaMeta(40, 0, 100, 200, true));    // 2 % de 40 es 0
        assertEquals(-1, Finanzas.periodosHastaMeta(0, 0, 100, 200, true));
    }

    @Test
    public void formatos() {
        assertEquals("2\u00A0%", Finanzas.tipo(200));
        assertEquals("1,5\u00A0%", Finanzas.tipo(150));
        assertEquals("0,25\u00A0%", Finanzas.tipo(25));
        assertEquals(150, Finanzas.puntosBasicos("1,5"));
        assertEquals(200, Finanzas.puntosBasicos("2"));
        assertEquals(-1, Finanzas.puntosBasicos("0"));
        assertEquals(-1, Finanzas.puntosBasicos("abc"));
        assertEquals(-1, Finanzas.puntosBasicos("1,234"));
        assertEquals("5,00 €", Finanzas.euros(500));
        assertEquals("0,05 €", Finanzas.euros(5));
        assertEquals(500, Finanzas.centimos(50, 10));
        assertEquals(-1, Finanzas.centimos(10, 3));
        assertEquals(50, Finanzas.porcentaje(40, 80));
        assertEquals(100, Finanzas.porcentaje(90, 80));
    }

    @Test
    public void laInflacionNoPierdeDecimalesComoElServidor() {
        // 1 % al mes sobre 10: 10,406 a los cuatro meses (sigue en 10) y 10,5101 al quinto (11).
        assertEquals(10, Finanzas.precioTrasInflacion(10, 100, 4));
        assertEquals(11, Finanzas.precioTrasInflacion(10, 100, 5));
        assertEquals(100, Finanzas.precioTrasInflacion(100, 100, 0));
        assertEquals(113, Finanzas.precioTrasInflacion(100, 100, 12));
        assertEquals(1, Finanzas.precioTrasInflacion(1, 1, 3));
    }

    @Test
    public void laParteDeAhorroDeLaPagaRedondeaHaciaAbajo() {
        assertEquals(30, Finanzas.ahorroDePaga(100, 30));
        assertEquals(3, Finanzas.ahorroDePaga(15, 25));
        assertEquals(0, Finanzas.ahorroDePaga(100, 0));
    }

    @Test
    public void elPremioPorBloquearEsElDelServidor() {
        assertEquals(20, Finanzas.premioBloqueo(200, 500, 2));
        assertEquals(5, Finanzas.premioBloqueo(500, 100, 1));
        assertEquals(1, Finanzas.premioBloqueo(50, 100, 2));
        assertEquals(0, Finanzas.premioBloqueo(50, 0, 10));
        assertEquals(300, Finanzas.premioBloqueo(300, 1000, 26)); // tope del 100 %
    }

    @Test
    public void minimoParaQueElInteresDeUnaMoneda() {
        assertEquals(50, Finanzas.minimoParaInteres(200));   // 2 %: 49 da 0, 50 da 1
        assertEquals(0, Finanzas.interes(49, 200));
        assertEquals(1, Finanzas.interes(50, 200));
        assertEquals(34, Finanzas.minimoParaInteres(300));   // 3 %: 34 × 3 % = 1,02
        assertEquals(10_000, Finanzas.minimoParaInteres(1));
        assertEquals(0, Finanzas.minimoParaInteres(0));
    }

    @Test
    public void lasBellotasSePasanAEurosRedondeandoAlCentimo() {
        assertEquals("2,50", Finanzas.eurosAproximados(25, 10));
        assertEquals("100,00", Finanzas.eurosAproximados(1000, 10));
        assertEquals("0,33", Finanzas.eurosAproximados(1, 3));
        assertEquals("0,00", Finanzas.eurosAproximados(0, 10));
    }

    @Test
    public void losEurosEscritosSePasanABellotas() {
        assertEquals(25, Finanzas.monedasDeEuros("2,5", 10));
        assertEquals(25, Finanzas.monedasDeEuros("2.50", 10));
        assertEquals(1000, Finanzas.monedasDeEuros(" 100 ", 10));
        assertEquals(-1, Finanzas.monedasDeEuros("", 10));
        assertEquals(-1, Finanzas.monedasDeEuros("abc", 10));
        assertEquals(-1, Finanzas.monedasDeEuros("-3", 10));
    }
}
