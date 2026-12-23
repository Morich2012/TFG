package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class PreciosTest {

    private static Dto.PrecioHistorico precio(String desde, long precio, String motivo) {
        Dto.PrecioHistorico p = new Dto.PrecioHistorico();
        p.desde = desde;
        p.precio = precio;
        p.motivo = motivo;
        return p;
    }

    @Test
    public void subeDesdeElPrecioQuePusoElAdulto() {
        Precios.Subida s = Precios.porInflacion(Arrays.asList(
                precio("2026-12-01T10:00:00Z", 103, "INFLACION"),
                precio("2026-11-01T10:00:00Z", 100, "ALTA"),
                precio("2027-01-01T10:00:00Z", 106, "INFLACION")));

        assertEquals(100, s.antes);
        assertEquals("2026-11-01T10:00:00Z", s.desde);
        assertEquals(106, s.ahora);
        assertEquals(2, s.subidas);
    }

    @Test
    public void siElAdultoLoCambioDespuesSeCuentaDesdeAhi() {
        Precios.Subida s = Precios.porInflacion(Arrays.asList(
                precio("2026-10-01T10:00:00Z", 50, "ALTA"),
                precio("2026-11-01T10:00:00Z", 52, "INFLACION"),
                precio("2026-11-15T10:00:00Z", 40, "EDICION"),
                precio("2026-12-01T10:00:00Z", 42, "INFLACION")));

        assertEquals(40, s.antes);
        assertEquals(42, s.ahora);
        assertEquals(1, s.subidas);
    }

    @Test
    public void sinSubidasPorInflacionNoHayNada() {
        assertNull(Precios.porInflacion(null));
        assertNull(Precios.porInflacion(Collections.emptyList()));
        assertNull(Precios.porInflacion(Collections.singletonList(precio("2026-11-01T10:00:00Z", 100, "ALTA"))));
        assertNull(Precios.porInflacion(Arrays.asList(
                precio("2026-11-01T10:00:00Z", 100, "ALTA"),
                precio("2026-12-01T10:00:00Z", 90, "EDICION"))));
    }

    @Test
    public void unPrecioTanBajoQueNoSubeNoCuentaComoSubida() {
        // Con un 1 % mensual, 10 monedas siguen en 10: el redondeo hacia abajo no lo sube.
        assertNull(Precios.porInflacion(Arrays.asList(
                precio("2026-11-01T10:00:00Z", 10, "ALTA"),
                precio("2026-12-01T10:00:00Z", 10, "INFLACION"))));
    }
}
