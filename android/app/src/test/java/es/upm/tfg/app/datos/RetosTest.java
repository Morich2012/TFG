package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class RetosTest {

    private static Dto.Reto reto(long id, String estado) {
        Dto.Reto r = new Dto.Reto();
        r.id = id;
        r.estado = estado;
        return r;
    }

    @Test
    public void cadaTipoPideLoMismoQueEnElServidor() {
        assertEquals(8, Retos.TIPOS.size());
        assertTrue(Retos.conObjetivo("AHORRAR_CANTIDAD"));
        assertTrue(Retos.conObjetivo("SALDO_MINIMO"));
        assertFalse(Retos.conObjetivo("CUMPLIR_PRESUPUESTO"));
        assertEquals(Retos.Categoria.SI, Retos.categoria("NO_GASTAR_EN_CATEGORIA"));
        assertEquals(Retos.Categoria.OPCIONAL, Retos.categoria("GASTAR_MENOS"));
        assertEquals(Retos.Categoria.NO, Retos.categoria("TASA_AHORRO"));
        assertTrue(Retos.objetivoValido("TASA_AHORRO", 100));
        assertFalse(Retos.objetivoValido("TASA_AHORRO", 101));
        assertTrue(Retos.objetivoValido("AHORRAR_CANTIDAD", 500));
        assertFalse(Retos.objetivoValido("COMPLETAR_TAREAS", 0));
    }

    @Test
    public void entreLosAbiertosPrimeroElDeLaSemanaMasCercana() {
        Dto.Reto lejano = reto(1, "PROPUESTO");
        lejano.semana = "2027-01-11";
        Dto.Reto cercano = reto(2, "PROPUESTO");
        cercano.semana = "2026-12-28";
        Dto.Reto medio = reto(3, "PROPUESTO");
        medio.semana = "2027-01-04";
        List<Dto.Reto> orden = Retos.ordenar(Arrays.asList(lejano, cercano, medio));
        assertEquals(2, orden.get(0).id);
        assertEquals(3, orden.get(1).id);
        assertEquals(1, orden.get(2).id);
    }

    @Test
    public void primeroLosQueEsperanRespuesta() {
        List<Dto.Reto> orden = Retos.ordenar(Arrays.asList(reto(1, "SUPERADO"), reto(2, "ACEPTADO"),
                reto(3, "PROPUESTO"), reto(4, "FALLADO")));
        assertEquals(3, orden.get(0).id);
        assertEquals(2, orden.get(1).id);
        assertEquals(1, orden.get(2).id);
        assertEquals(4, orden.get(3).id);
        assertTrue(Retos.abierto(orden.get(1)));
        assertFalse(Retos.abierto(orden.get(2)));
    }
}
