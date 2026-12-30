package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import org.junit.Test;

public class LeccionesTest {

    /** Las 20 mecánicas del catálogo (V6 a V20). */
    private static final List<String> MECANICAS = Arrays.asList("TAREAS", "PAGA", "MONEDERO", "TIENDA",
            "HUCHA_META", "HUCHA_SOLIDARIA", "INTERES_SIMPLE", "HUCHA_BLOQUEADA", "PRESUPUESTO", "LISTA_DESEOS",
            "COMPARAR_PRECIOS", "OFERTA_DEMANDA", "TRANSFERENCIAS", "INTERES_COMPUESTO", "INFLACION",
            "ADELANTO_PAGA", "PRESTAMOS", "ESTADO_FAMILIAR", "SERVICIOS", "SUSCRIPCIONES");

    @Test
    public void cadaMecanicaTieneSuLeccion() {
        assertEquals(new HashSet<>(MECANICAS), Lecciones.TEXTOS.keySet());
        assertTrue(Lecciones.hay("PRESTAMOS"));
        assertTrue(!Lecciones.hay("NO_EXISTE"));
    }

    @Test
    public void lasRespuestasIncluyenLaCorrectaYCambianDeOrden() {
        String[] leccion = {"palabra", "qué es", "p1", "p2", "p3", "p4", "¿?", "bien", "mal1", "mal2", "porque"};
        java.util.Set<Integer> posiciones = new HashSet<>();
        for (int semilla = 0; semilla < 30; semilla++) {
            List<String> r = Lecciones.respuestas(leccion, new Random(semilla));
            assertEquals(new HashSet<>(Arrays.asList("bien", "mal1", "mal2")), new HashSet<>(r));
            posiciones.add(r.indexOf("bien"));
        }
        assertEquals(3, posiciones.size()); // la correcta no está siempre en el mismo sitio
    }

    @Test
    public void lasPosicionesSalenDelFinalSeaCualSeaElNumeroDePasos() {
        String[] corta = {"palabra", "qué es", "p1", "¿?", "bien", "mal1", "mal2", "porque"};
        assertEquals(1, Lecciones.pasos(corta));
        assertEquals("¿?", corta[Lecciones.pregunta(corta)]);
        assertEquals("bien", corta[Lecciones.correcta(corta)]);
        assertEquals("porque", corta[Lecciones.explicacion(corta)]);
        String[] larga = {"palabra", "qué es", "p1", "p2", "p3", "p4", "p5", "¿?", "bien", "mal1", "mal2", "porque"};
        assertEquals(5, Lecciones.pasos(larga));
        assertEquals("bien", larga[Lecciones.correcta(larga)]);
    }
}
