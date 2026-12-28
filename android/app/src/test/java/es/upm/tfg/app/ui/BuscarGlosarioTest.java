package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import es.upm.tfg.app.datos.Glosario.Termino;

public class BuscarGlosarioTest {

    private static final List<GlosarioActivity.Entrada> TODAS = Arrays.asList(
            new GlosarioActivity.Entrada(Termino.INTERES, "interés", "Lo que te dan por dejar el dinero guardado.", ""),
            new GlosarioActivity.Entrada(Termino.AHORRAR, "ahorrar", "Guardar dinero para más adelante.", ""),
            new GlosarioActivity.Entrada(Termino.PRESTAMO, "préstamo", "Dinero que te dejan y devuelves.", ""));

    @Test
    public void sin_buscar_salen_todas() {
        assertEquals(3, GlosarioActivity.filtrar(TODAS, "").size());
        assertEquals(3, GlosarioActivity.filtrar(TODAS, "   ").size());
    }

    @Test
    public void busca_sin_tildes_ni_mayusculas() {
        assertEquals(Termino.INTERES, GlosarioActivity.filtrar(TODAS, "INTERES").get(0).termino);
        assertEquals(Termino.PRESTAMO, GlosarioActivity.filtrar(TODAS, "prestamo").get(0).termino);
    }

    @Test
    public void busca_tambien_en_la_explicacion_y_todas_las_palabras() {
        assertEquals(2, GlosarioActivity.filtrar(TODAS, "guarda").size());
        assertEquals(1, GlosarioActivity.filtrar(TODAS, "guardar adelante").size());
        assertEquals(0, GlosarioActivity.filtrar(TODAS, "bicicleta").size());
    }

    @Test
    public void la_palabra_empieza_en_mayuscula() {
        assertEquals("Interés", TODAS.get(0).palabra);
    }
}
