package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** Qué mecánicas bloqueadas ve el hijo con candado y cuáles no se le enseñan. */
public class DesbloqueosTest {

    private static Dto.MecanicaMiembro mecanica(String codigo, int etapa, int nivel, String estado, String ajuste) {
        Dto.MecanicaMiembro m = new Dto.MecanicaMiembro();
        m.codigo = codigo;
        m.etapa = etapa;
        m.nivelMinimo = nivel;
        m.estado = estado;
        m.ajuste = ajuste;
        return m;
    }

    @Test
    public void seVeConCandadoLoQueSeAbreEnPocosNiveles() {
        assertTrue(Desbloqueos.cercana(mecanica("HUCHA_META", 1, 2, "BLOQUEADA", "AUTOMATICA"), 1, 1));
        assertTrue(Desbloqueos.cercana(mecanica("INTERES_SIMPLE", 2, 5, "BLOQUEADA", "AUTOMATICA"), 2, 1));
        assertFalse("cinco niveles por encima",
                Desbloqueos.cercana(mecanica("INTERES_SIMPLE", 2, 5, "BLOQUEADA", "AUTOMATICA"), 1, 1));
        assertFalse("dos etapas por encima",
                Desbloqueos.cercana(mecanica("INFLACION", 3, 11, "BLOQUEADA", "AUTOMATICA"), 9, 1));
    }

    @Test
    public void noSeVeLoDesactivadoPorLosPadresNiLoQueNoExiste() {
        assertFalse(Desbloqueos.cercana(mecanica("TIENDA", 1, 1, "BLOQUEADA", "DESACTIVADA"), 1, 1));
        assertFalse(Desbloqueos.cercana(mecanica("HUCHA_SOLIDARIA", 1, 3, "NO_DISPONIBLE", "AUTOMATICA"), 1, 1));
        assertFalse(Desbloqueos.cercana(mecanica("TIENDA", 1, 1, "DESBLOQUEADA", "AUTOMATICA"), 1, 1));
    }

    @Test
    public void proximasMantieneElOrdenDelServidor() {
        List<Dto.MecanicaMiembro> lista = Arrays.asList(
                mecanica("TIENDA", 1, 1, "DESBLOQUEADA", "AUTOMATICA"),
                mecanica("HUCHA_META", 1, 2, "BLOQUEADA", "AUTOMATICA"),
                mecanica("HUCHA_SOLIDARIA", 1, 3, "NO_DISPONIBLE", "AUTOMATICA"),
                mecanica("INTERES_SIMPLE", 2, 5, "BLOQUEADA", "AUTOMATICA"));
        List<Dto.MecanicaMiembro> proximas = Desbloqueos.proximas(lista, 2, 1);
        assertEquals(2, proximas.size());
        assertEquals("HUCHA_META", proximas.get(0).codigo);
        assertEquals("INTERES_SIMPLE", proximas.get(1).codigo);
        assertEquals(0, Desbloqueos.proximas(null, 1, 1).size());
        assertNull(Desbloqueos.buscar(null, "TIENDA"));
        assertEquals("TIENDA", Desbloqueos.buscar(lista, "TIENDA").codigo);
    }
}
