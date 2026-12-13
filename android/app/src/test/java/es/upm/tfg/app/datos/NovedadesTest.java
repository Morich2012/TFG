package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;

import org.junit.Test;

public class NovedadesTest {

    private static Novedades.Foto foto(int nivel, String mecanicas, String logros) {
        return new Novedades.Foto(nivel, conjunto(mecanicas), conjunto(logros));
    }

    private static LinkedHashSet<String> conjunto(String s) {
        return s.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(s.split(",")));
    }

    @Test
    public void subirDeNivelTraeLasMecanicasYLogrosNuevos() {
        Novedades n = Novedades.entre(foto(1, "TAREAS,TIENDA", "PRIMERA_TAREA"),
                foto(2, "TAREAS,TIENDA,HUCHA_META", "PRIMERA_TAREA,PRIMERA_COMPRA"));
        assertTrue(n.subioDeNivel());
        assertEquals(Collections.singletonList("HUCHA_META"), n.desbloqueadas);
        assertEquals(Collections.singletonList("PRIMERA_COMPRA"), n.logros);
    }

    @Test
    public void laPrimeraVezNoHayNovedadesYSinCambiosTampoco() {
        assertFalse(Novedades.entre(null, foto(3, "TAREAS", "PRIMERA_TAREA")).hay());
        assertFalse(Novedades.entre(foto(3, "TAREAS", "X"), foto(3, "TAREAS", "X")).hay());
        // Si los padres desactivan una mecánica no es una novedad.
        assertFalse(Novedades.entre(foto(3, "TAREAS,TIENDA", ""), foto(3, "TAREAS", "")).hay());
    }

    @Test
    public void laFotoSeGuardaYSeLee() {
        Novedades.Foto f = foto(4, "TAREAS,HUCHA_META", "");
        Novedades.Foto leida = Novedades.Foto.leer(f.texto());
        assertEquals(f.texto(), leida.texto());
        assertNull(Novedades.Foto.leer("basura"));
        assertNull(Novedades.Foto.leer(null));
    }
}
