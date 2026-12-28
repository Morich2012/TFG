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

    private static Dto.Cuenta hucha(long id, long titular, long saldo, Long meta) {
        Dto.Cuenta c = cuenta("HUCHA", titular, saldo);
        c.id = id;
        c.meta = meta;
        return c;
    }

    private static Dto.Asignacion asignacion(long hijo, String estado) {
        Dto.Asignacion a = new Dto.Asignacion();
        a.hijoId = hijo;
        a.estado = estado;
        return a;
    }

    @Test
    public void laHuchaDestacadaEsLaMasAvanzadaDeLasQueAunNoHanLlegadoASuMeta() {
        List<Dto.Cuenta> cuentas = Arrays.asList(hucha(1, 3, 100, 100L), hucha(2, 3, 30, 100L),
                hucha(3, 3, 60, 100L), hucha(4, 3, 500, null), hucha(5, 4, 99, 100L));
        assertEquals(3, Resumenes.huchaDestacada(cuentas, 3).id);
        assertEquals(60, Resumenes.porcentaje(Resumenes.huchaDestacada(cuentas, 3)));
    }

    @Test
    public void siTodasEstanLlenasSeEnsenaLaMasAvanzadaYSinMetaNinguna() {
        List<Dto.Cuenta> llenas = Arrays.asList(hucha(1, 3, 100, 100L), hucha(2, 3, 150, 100L));
        assertEquals(2, Resumenes.huchaDestacada(llenas, 3).id);
        assertEquals(100, Resumenes.porcentaje(Resumenes.huchaDestacada(llenas, 3)));
        assertNull(Resumenes.huchaDestacada(Collections.singletonList(hucha(1, 3, 10, null)), 3));
    }

    @Test
    public void lasTareasDeHoyCuentanEntregadasYAprobadasComoHechas() {
        List<Dto.Asignacion> hoy = Arrays.asList(asignacion(3, "HECHA"), asignacion(3, "APROBADA"),
                asignacion(3, "PENDIENTE"), asignacion(3, "CADUCADA"), asignacion(4, "HECHA"));
        assertEquals(2, Resumenes.hoy(hoy, 3)[0]);
        assertEquals(4, Resumenes.hoy(hoy, 3)[1]);
        assertEquals(1, Resumenes.porRevisar(hoy, 3));
        assertEquals(0, Resumenes.hoy(hoy, 9)[1]);
    }
}
