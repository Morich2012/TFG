package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class CosteCompraTest {

    private static Dto.Asignacion aprobada(long tarea, String titulo, long paga, String fecha) {
        Dto.Asignacion a = new Dto.Asignacion();
        a.tareaId = tarea;
        a.titulo = titulo;
        a.recompensa = paga;
        a.fecha = fecha;
        return a;
    }

    @Test
    public void laTareaQueMasHaceConSuPagaMasReciente() {
        CosteCompra.Tarea t = CosteCompra.tareaHabitual(Arrays.asList(
                aprobada(1, "Hacer la cama", 3, "2026-12-01"),
                aprobada(2, "Pasear a Nala", 8, "2026-12-02"),
                aprobada(1, "Hacer la cama", 4, "2026-12-10"),
                aprobada(3, "Sin pago", 0, "2026-12-11"),
                aprobada(3, "Sin pago", 0, "2026-12-12")));
        assertEquals("Hacer la cama", t.titulo);
        assertEquals(4, t.paga);
        // Empate: la de la aprobación más reciente.
        assertEquals("Pasear a Nala", CosteCompra.tareaHabitual(Arrays.asList(
                aprobada(1, "Hacer la cama", 3, "2026-12-01"),
                aprobada(2, "Pasear a Nala", 8, "2026-12-02"))).titulo);
        assertNull(CosteCompra.tareaHabitual(Collections.emptyList()));
    }

    @Test
    public void vecesYSemanas() {
        assertEquals(3, CosteCompra.veces(20, 8));
        assertEquals(2, CosteCompra.veces(16, 8));
        assertEquals(-1, CosteCompra.veces(16, 0));
        assertEquals(3, CosteCompra.semanasDeRetraso(20, 8));
        assertEquals(-1, CosteCompra.semanasDeRetraso(20, 0));
    }
}
