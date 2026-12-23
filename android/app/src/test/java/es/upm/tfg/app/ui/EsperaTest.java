package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import es.upm.tfg.app.datos.ErrorApi;

public class EsperaTest {

    private final List<ErrorApi> avisos = new ArrayList<>();

    @Test
    public void avisaUnaSolaVezCuandoRespondenTodas() {
        Espera espera = new Espera(3, avisos::add);
        espera.ok();
        espera.ok();
        assertEquals(0, avisos.size());
        espera.ok();
        assertEquals(1, avisos.size());
        assertNull(avisos.get(0));
    }

    @Test
    public void guardaElPrimerErrorAunqueLleguenMas() {
        ErrorApi primero = new ErrorApi("NO_ENCONTRADO", "uno");
        Espera espera = new Espera(3, avisos::add);
        espera.error(primero);
        espera.ok();
        espera.error(new ErrorApi("SIN_CONEXION", "dos"));
        assertEquals(1, avisos.size());
        assertSame(primero, avisos.get(0));
    }

    @Test
    public void siFaltaUnaRespuestaNoAvisa() {
        // Si una pantalla cuenta mal las llamadas (p. ej. 6 en lugar de 5), se queda cargando para siempre.
        Espera espera = new Espera(6, avisos::add);
        for (int i = 0; i < 5; i++) {
            espera.ok();
        }
        assertEquals(0, avisos.size());
    }
}
