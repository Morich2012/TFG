package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import es.upm.tfg.app.R;

public class IconosTest {

    @Test
    public void cadaCodigoTieneSuDibujo() {
        for (int i = 0; i < Iconos.CODIGOS.length; i++) {
            assertEquals(i, Iconos.posicion(Iconos.CODIGOS[i]));
            assertEquals(Iconos.dibujo(i), Iconos.dibujo(Iconos.CODIGOS[i], null));
        }
    }

    @Test
    public void losCodigosAntiguosSeTraducen() {
        assertEquals(Iconos.posicion("juguete"), Iconos.posicion("cromos"));
        assertEquals(Iconos.posicion("chuches"), Iconos.posicion("pizza"));
        assertEquals(-1, Iconos.posicion("no-existe"));
    }

    @Test
    public void sinCodigoConocidoSeUsaElDelTipo() {
        assertEquals(Iconos.dibujo(Iconos.posicion("euro")), Iconos.dibujo(null, "DINERO_REAL"));
        assertEquals(Iconos.dibujo(Iconos.posicion("excursion")), Iconos.dibujo("raro", "ACTIVIDAD"));
        assertEquals(Iconos.dibujo(Iconos.posicion("regalo")), Iconos.dibujo(null, "REGALO"));
    }

    @Test
    public void lasCategoriasDelServidorTienenDibujo() {
        assertEquals(R.drawable.icono_chuches, Iconos.categoria("caramelo"));
        assertEquals(R.drawable.icono_ropa, Iconos.categoria("camiseta"));
        assertEquals(R.drawable.icono_pantalla, Iconos.categoria("movil"));
        assertEquals(R.drawable.icono_mando, Iconos.categoria("mando"));
        assertEquals(R.drawable.icono_otros, Iconos.categoria("categoria"));
        assertEquals(R.drawable.icono_otros, Iconos.categoria(null));
        assertNotEquals(R.drawable.icono_otros, Iconos.categoria("euro"));
    }
}
