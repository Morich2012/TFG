package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class ResumenesTest {

    private static Dto.Cuenta cuenta(String tipo, Long titular, long saldo) {
        Dto.Cuenta c = new Dto.Cuenta();
        c.tipo = tipo;
        c.titularId = titular;
        c.saldo = saldo;
        return c;
    }

    private static Dto.Reto reto(long id, long hijo, String estado, String semana) {
        Dto.Reto r = new Dto.Reto();
        r.id = id;
        r.hijoId = hijo;
        r.estado = estado;
        r.semana = semana;
        return r;
    }

    @Test
    public void sumaLasHuchasDeCadaHijoYSeparaElMonedero() {
        List<Dto.Cuenta> cuentas = Arrays.asList(cuenta("MONEDERO", 3L, 120), cuenta("HUCHA", 3L, 80),
                cuenta("HUCHA", 3L, 20), cuenta("HUCHA", 4L, 5), cuenta("BANCO", null, 1000));
        Map<Long, Long> huchas = Resumenes.enHuchas(cuentas);
        assertEquals(Long.valueOf(100), huchas.get(3L));
        assertEquals(Long.valueOf(5), huchas.get(4L));
        assertEquals(Long.valueOf(120), Resumenes.monederos(cuentas).get(3L));
        assertNull(Resumenes.monederos(cuentas).get(4L));
    }

    @Test
    public void elRetoAceptadoVaAntesQueElPropuesto() {
        List<Dto.Reto> retos = Arrays.asList(reto(1, 3, "PROPUESTO", "2026-W52"), reto(2, 3, "ACEPTADO", "2026-W51"),
                reto(3, 4, "ACEPTADO", "2026-W52"));
        assertEquals(2, Resumenes.retoActual(retos, 3).id);
    }

    @Test
    public void entreDosIgualesGanaLaSemanaMasReciente() {
        List<Dto.Reto> retos = Arrays.asList(reto(1, 3, "PROPUESTO", "2026-W51"), reto(2, 3, "PROPUESTO", "2026-W52"));
        assertEquals(2, Resumenes.retoActual(retos, 3).id);
    }

    @Test
    public void losRetosTerminadosNoCuentan() {
        List<Dto.Reto> retos = Arrays.asList(reto(1, 3, "SUPERADO", "2026-W52"), reto(2, 3, "RETIRADO", "2026-W52"));
        assertNull(Resumenes.retoActual(retos, 3));
        assertNull(Resumenes.retoActual(Collections.emptyList(), 3));
    }
}
