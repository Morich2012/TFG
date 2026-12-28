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
    public void cadaPremioConUnaTareaDistintaYOtroRepartoCadaDia() {
        java.util.List<CosteCompra.Tarea> tareas = CosteCompra.tareasDistintas(Arrays.asList(
                aprobada(3, "Pasear a Nala", 8, "2026-12-02"),
                aprobada(1, "Hacer la cama", 3, "2026-12-01"),
                aprobada(1, "Hacer la cama", 4, "2026-12-10"),
                aprobada(2, "Poner la mesa", 5, null),
                aprobada(4, "Sin pago", 0, "2026-12-11")));
        assertEquals(3, tareas.size());
        assertEquals("Hacer la cama", tareas.get(0).titulo);
        assertEquals(4, tareas.get(0).paga);

        java.util.List<Long> premios = Arrays.asList(10L, 11L, 12L);
        java.util.Map<Long, CosteCompra.Tarea> hoy = CosteCompra.tareaDeCadaPremio(premios, tareas, 20_000);
        assertEquals(3, new java.util.HashSet<>(hoy.values()).size());
        // El mismo día, el mismo reparto (no cambia al recargar).
        assertEquals(hoy, CosteCompra.tareaDeCadaPremio(premios, tareas, 20_000));
        // En una semana de días, el premio 10 no sale siempre con la misma tarea.
        java.util.Set<String> delPremio = new java.util.HashSet<>();
        for (long dia = 20_000; dia < 20_007; dia++) {
            delPremio.add(CosteCompra.tareaDeCadaPremio(premios, tareas, dia).get(10L).titulo);
        }
        assertEquals(true, delPremio.size() > 1);
        // Con más premios que tareas, se repiten lo menos posible.
        java.util.Map<Long, CosteCompra.Tarea> cinco = CosteCompra.tareaDeCadaPremio(
                Arrays.asList(1L, 2L, 3L, 4L, 5L), tareas, 7);
        assertEquals(3, new java.util.HashSet<>(cinco.values()).size());
        assertEquals(0, CosteCompra.tareaDeCadaPremio(premios, Collections.emptyList(), 7).size());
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
