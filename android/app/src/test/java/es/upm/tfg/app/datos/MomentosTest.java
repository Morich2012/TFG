package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class MomentosTest {

    private static Dto.EventoExperiencia evento(String motivo, String descripcion, String creadoEn) {
        Dto.EventoExperiencia e = new Dto.EventoExperiencia();
        e.motivo = motivo;
        e.descripcion = descripcion;
        e.creadoEn = creadoEn;
        return e;
    }

    private static Dto.Movimiento movimiento(String sentido, String creadoEn) {
        Dto.Movimiento m = new Dto.Movimiento();
        m.sentido = sentido;
        m.creadoEn = creadoEn;
        return m;
    }

    @Test
    public void soloLosMomentosQueImportanYNoVistos() {
        List<Dto.EventoExperiencia> eventos = Arrays.asList(
                evento("META_CUMPLIDA", "Meta cumplida: Patines", "2026-12-20T10:00:00+01:00"),
                evento("TAREA_APROBADA", "Tarea: Pasear a Nala", "2026-12-20T09:00:00+01:00"),
                evento("LOGRO_PRIMERA_META", "Logro: Primera meta", "2026-12-20T08:00:00+01:00"),
                evento("RETO_SUPERADO", "RETO_SUPERADO", "2026-12-19T08:00:00+01:00"));
        List<Momentos.Momento> todos = Momentos.nuevos(eventos, null);
        assertEquals(3, todos.size());
        assertEquals(Momentos.Tipo.HUCHA_LLENA, todos.get(0).tipo);
        assertEquals("Patines", todos.get(0).nombre);
        assertEquals("Primera meta", todos.get(1).nombre);
        assertEquals(Momentos.Tipo.RETO_SUPERADO, todos.get(2).tipo);

        String visto = Momentos.masReciente(todos, null);
        assertEquals("2026-12-20T10:00:00+01:00", visto);
        assertTrue(Momentos.nuevos(eventos, visto).isEmpty());
        // Mismo instante escrito en otra zona: también está visto.
        assertTrue(Momentos.nuevos(eventos, "2026-12-20T09:00:00Z").isEmpty());
        assertEquals(1, Momentos.nuevos(eventos, "2026-12-20T07:30:00Z").size());
    }

    @Test
    public void semanasQueHaTardadoEnLlenarla() {
        LocalDate hoy = LocalDate.of(2026, 12, 20);
        List<Dto.Movimiento> movimientos = Arrays.asList(
                movimiento("SALIDA", "2026-10-01T10:00:00Z"),
                movimiento("ENTRADA", "2026-11-22T10:00:00Z"),
                movimiento("ENTRADA", "2026-12-15T10:00:00Z"));
        assertEquals(4, Momentos.semanasTardadas(movimientos, hoy, ZoneOffset.UTC));
        assertEquals(1, Momentos.semanasTardadas(
                Collections.singletonList(movimiento("ENTRADA", "2026-12-20T10:00:00Z")), hoy, ZoneOffset.UTC));
        assertEquals(-1, Momentos.semanasTardadas(Collections.emptyList(), hoy, ZoneOffset.UTC));
    }
}
