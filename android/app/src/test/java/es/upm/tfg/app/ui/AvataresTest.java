package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import es.upm.tfg.app.R;

public class AvataresTest {

    @Test
    public void cadaCodigoTieneSuAnimal() {
        assertEquals(1, Avatares.numero("avatar-1"));
        assertEquals(8, Avatares.numero("avatar-8"));
        assertEquals(R.drawable.avatar_4, Avatares.dibujo("avatar-4"));
        assertEquals("avatar-6", Avatares.codigo(6));
    }

    @Test
    public void unAvatarDesconocidoEsElZorro() {
        assertEquals(1, Avatares.numero(null));
        assertEquals(1, Avatares.numero("avatar-9"));
        assertEquals(1, Avatares.numero("avatar-x"));
        assertEquals(R.drawable.avatar_1, Avatares.dibujo("gato"));
    }
}
