package es.upm.tfg.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import es.upm.tfg.app.R;

public class TarjetaTest {

    private static Tarjeta.Builder sobre() {
        return Tarjeta.de("sobre-1", "Ocio").cifra("3 de 10").detalle("Te quedan 7 monedas.")
                .icono(R.drawable.icono_entrada, R.drawable.fondo_sobre).progreso(30, R.color.bien);
    }

    @Test
    public void lasAccionesNoCuentanComoContenido() {
        // Por eso el adaptador busca la acción al pulsar: DiffUtil no repinta si solo cambia la acción.
        Tarjeta a = sobre().principal("Cambiar", () -> { }, true).crear();
        Tarjeta b = sobre().principal("Cambiar", () -> { }, true).crear();
        assertTrue(a.mismoContenido(b));
    }

    @Test
    public void cambiarElColorOElFondoDelIconoEsOtroContenido() {
        assertFalse(sobre().crear().mismoContenido(sobre().progreso(85, R.color.aviso).crear()));
        Tarjeta sinSobre = Tarjeta.de("sobre-1", "Ocio").cifra("3 de 10").detalle("Te quedan 7 monedas.")
                .icono(R.drawable.icono_entrada).progreso(30, R.color.bien).crear();
        assertFalse(sobre().crear().mismoContenido(sinSobre));
        assertFalse(sobre().crear().mismoContenido(sobre().ardilla("¡Cuidado!").crear()));
    }
}
