package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class ConsejosTest {

    private static Dto.Cuenta hucha(long saldo, Long meta) {
        Dto.Cuenta c = new Dto.Cuenta();
        c.tipo = "HUCHA";
        c.saldo = saldo;
        c.meta = meta;
        return c;
    }

    @Test
    public void laMasCercanaEsLaMasAvanzadaEnProporcion() {
        Dto.Cuenta patines = hucha(80, 100L);   // 80 %
        Dto.Cuenta bici = hucha(150, 300L);     // 50 %
        assertSame(patines, Consejos.huchaMasCercana(Arrays.asList(bici, patines)));
    }

    @Test
    public void ignoraLasCumplidasYLasQueNoTienenMeta() {
        Dto.Cuenta cumplida = hucha(100, 100L);
        Dto.Cuenta sinMeta = hucha(40, null);
        Dto.Cuenta bici = hucha(10, 300L);
        assertSame(bici, Consejos.huchaMasCercana(Arrays.asList(cumplida, sinMeta, bici)));
        assertNull(Consejos.huchaMasCercana(Arrays.asList(cumplida, sinMeta)));
        assertNull(Consejos.huchaMasCercana(Collections.<Dto.Cuenta>emptyList()));
    }

    @Test
    public void aIgualProporcionGanaLaQueMenosLeFalta() {
        Dto.Cuenta grande = hucha(100, 200L);
        Dto.Cuenta pequena = hucha(10, 20L);
        assertSame(pequena, Consejos.huchaMasCercana(Arrays.asList(grande, pequena)));
    }

    @Test
    public void faltaYPorcentaje() {
        assertEquals(20, Consejos.falta(hucha(80, 100L)));
        assertEquals(80, Consejos.porcentaje(hucha(80, 100L)));
        assertEquals(33, Consejos.porcentaje(hucha(1, 3L)));
        assertEquals(0, Consejos.porcentaje(hucha(5, null)));
    }

    @Test
    public void semanasRedondeaHaciaArriba() {
        assertEquals(2, Consejos.semanasHasta(20, 10));
        assertEquals(3, Consejos.semanasHasta(21, 10));
        assertEquals(0, Consejos.semanasHasta(0, 10));
    }

    @Test(expected = IllegalArgumentException.class)
    public void sinAhorroSemanalNoSeCalcula() {
        Consejos.semanasHasta(20, 0);
    }

    @Test
    public void elConsejoDelDiaEstaEnRangoYCambiaDeUnDiaAOtro() {
        LocalDate hoy = LocalDate.of(2026, 12, 20);
        int a = Consejos.delDia(hoy, 8);
        int b = Consejos.delDia(hoy.plusDays(1), 8);
        assertEquals(a, Consejos.delDia(hoy, 8));
        assertEquals((a + 1) % 8, b);
    }
}
