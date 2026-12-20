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

    private static Novedades.Foto completa(int etapa, String huchas, String retos) {
        return new Novedades.Foto(3, etapa, 10 * etapa, conjunto("TAREAS"), conjunto(""), conjunto(huchas),
                conjunto(retos));
    }

    @Test
    public void nuevaEtapaHuchaLlenaYRetoSuperado() {
        Novedades n = Novedades.entre(completa(1, "4", ""), completa(2, "4,9", "12"));
        assertTrue(n.cambioDeEtapa());
        assertEquals(Collections.singletonList("9"), n.huchasLlenas);
        assertEquals(Collections.singletonList("12"), n.retosSuperados);
        assertEquals(10, n.puntos);
        assertTrue(n.hay());
    }

    @Test
    public void unaFotoAntiguaNoCelebraLoQueYaHabia() {
        // Guardada por la versión anterior: sin etapa, huchas ni retos.
        Novedades.Foto antigua = Novedades.Foto.leer("3;TAREAS;");
        Novedades n = Novedades.entre(antigua, completa(2, "4", "12"));
        assertFalse(n.cambioDeEtapa());
        assertTrue(n.huchasLlenas.isEmpty());
        assertTrue(n.retosSuperados.isEmpty());
        assertEquals(0, n.puntos);
        assertFalse(n.hay());
    }

    @Test
    public void unaHuchaYaCelebradaEnHuchasNoSeRepiteEnElInicio() {
        String guardada = Novedades.Foto.conHuchaLlena(completa(1, "4", "").texto(), "9");
        Novedades n = Novedades.entre(Novedades.Foto.leer(guardada), completa(1, "4,9", ""));
        assertTrue(n.huchasLlenas.isEmpty());
        assertNull(Novedades.Foto.conHuchaLlena(null, "9"));
    }

    @Test
    public void laFotoSeGuardaYSeLee() {
        Novedades.Foto f = foto(4, "TAREAS,HUCHA_META", "");
        Novedades.Foto leida = Novedades.Foto.leer(f.texto());
        assertEquals(f.texto(), leida.texto());
        assertNull(Novedades.Foto.leer("basura"));
        assertNull(Novedades.Foto.leer(null));
        Novedades.Foto c = completa(2, "4,9", "12");
        assertEquals(c.texto(), Novedades.Foto.leer(c.texto()).texto());
    }
}
