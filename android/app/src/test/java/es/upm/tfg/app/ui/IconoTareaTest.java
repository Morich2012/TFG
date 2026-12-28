package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import es.upm.tfg.app.R;

public class IconoTareaTest {

    private static int dibujo(String titulo) {
        return IconoTarea.de(titulo, false).dibujo;
    }

    @Test
    public void reconoceLasTareasDeCasaSinFijarseEnTildesNiMayusculas() {
        assertEquals(R.drawable.ic_tarea_cama, dibujo("Hacer la cama"));
        assertEquals(R.drawable.ic_tarea_mascota, dibujo("Pasear al perro"));
        assertEquals(R.drawable.ic_tarea_mesa, dibujo("Poner la mesa"));
        assertEquals(R.drawable.ic_tarea_ordenar, dibujo("Ordenar el cuarto"));
        assertEquals(R.drawable.ic_tarea_agua, dibujo("Fregar los PLATOS"));
        assertEquals(R.drawable.ic_tarea_ordenar, dibujo("Recoger la habitación"));
        assertEquals(R.drawable.ic_diccionario, dibujo("Leer 20 minutos"));
    }

    @Test
    public void soloCuentaElPrincipioDeUnaPalabra() {
        assertEquals(R.drawable.ic_nav_tareas, dibujo("Enviar la remesa"));
        assertEquals(R.drawable.ic_nav_tareas, dibujo("Ayudar a la abuela"));
        assertEquals(R.drawable.ic_nav_tareas, dibujo(null));
    }

    @Test
    public void lasDeVideoLlevanElDelVideo() {
        assertEquals(R.drawable.ic_video, IconoTarea.de("Hacer la cama", true).dibujo);
    }
}
