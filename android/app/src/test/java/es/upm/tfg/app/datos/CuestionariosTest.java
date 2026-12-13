package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class CuestionariosTest {

    private static final Instant AHORA = Instant.parse("2027-01-10T10:00:00Z");

    private static Dto.IntentoResultado intento(long miembro, String codigo, String momento, String cuando) {
        Dto.IntentoResultado r = new Dto.IntentoResultado();
        r.miembroId = miembro;
        r.cuestionario = codigo;
        r.momento = momento;
        r.respondidoEn = cuando;
        return r;
    }

    @Test
    public void sinNadaTocaElInicialAunqueOtroLoHayaHecho() {
        Cuestionarios.Turno t = Cuestionarios.turno(Collections.singletonList(
                intento(9, Cuestionarios.HIJOS, "INICIAL", "2027-01-01T10:00:00Z")), 3, Cuestionarios.HIJOS, AHORA);
        assertEquals("INICIAL", t.momento);
        assertNull(t.inicial);
    }

    @Test
    public void elFinalEsperaUnaSemanaDesdeElInicial() {
        Cuestionarios.Turno t = Cuestionarios.turno(Collections.singletonList(
                intento(3, Cuestionarios.HIJOS, "INICIAL", "2027-01-05T09:00:00+01:00")), 3, Cuestionarios.HIJOS, AHORA);
        assertNull(t.momento);
        assertEquals(Instant.parse("2027-01-12T08:00:00Z"), t.finalDesde);

        t = Cuestionarios.turno(Collections.singletonList(
                intento(3, Cuestionarios.HIJOS, "INICIAL", "2027-01-03T10:00:00Z")), 3, Cuestionarios.HIJOS, AHORA);
        assertEquals("FINAL", t.momento);
    }

    @Test
    public void conLosDosHechosHaTerminado() {
        Cuestionarios.Turno t = Cuestionarios.turno(Arrays.asList(
                intento(3, Cuestionarios.HIJOS, "INICIAL", "2026-12-20T10:00:00Z"),
                intento(3, Cuestionarios.HIJOS, "FINAL", "2027-01-08T10:00:00Z")), 3, Cuestionarios.HIJOS, AHORA);
        assertNull(t.momento);
        assertTrue(t.terminado());
    }
}
