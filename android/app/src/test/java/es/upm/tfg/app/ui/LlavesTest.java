package es.upm.tfg.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import es.upm.tfg.app.datos.Dto;

public class LlavesTest {

    private static Dto.Video video(long id, String mecanica, boolean pregunta, boolean visto, boolean acertado) {
        Dto.Video v = new Dto.Video();
        v.id = id;
        v.mecanica = mecanica;
        v.pregunta = pregunta ? new Dto.PreguntaVideo() : null;
        v.visto = visto;
        v.acertado = acertado;
        return v;
    }

    private static Dto.MecanicaMiembro mecanica(String codigo, String estado) {
        Dto.MecanicaMiembro m = new Dto.MecanicaMiembro();
        m.codigo = codigo;
        m.estado = estado;
        return m;
    }

    @Test
    public void laPantallaNoSeAbreHastaAcertarUnoDeSusVideos() {
        Dto.Video a = video(14, "PRESUPUESTO", true, false, false);
        Dto.Video b = video(13, "PRESUPUESTO", true, true, false);
        // Visto pero sin acertar no abre; de los dos, el primero.
        assertSame(b, Llaves.llave(Arrays.asList(a, b), "PRESUPUESTO"));
        // El recomendado va antes.
        a.recomendado = true;
        assertSame(a, Llaves.llave(Arrays.asList(a, b), "PRESUPUESTO"));
        // Acertado uno, ya está abierta.
        b.acertado = true;
        assertNull(Llaves.llave(Arrays.asList(a, b), "PRESUPUESTO"));
        // Sin pregunta, basta con verlo.
        assertNull(Llaves.llave(Collections.singletonList(video(1, "PRESTAMOS", false, true, false)), "PRESTAMOS"));
    }

    @Test
    public void sinVideosOcultosOFueraDeYoNoHayLlave() {
        Dto.Video oculto = video(1, "PRESUPUESTO", true, false, false);
        oculto.oculto = true;
        assertNull(Llaves.llave(Collections.singletonList(oculto), "PRESUPUESTO"));
        assertNull(Llaves.llave(Collections.emptyList(), "PRESUPUESTO"));
        assertNull(Llaves.llave(null, "PRESUPUESTO"));
        // Las pestañas de abajo (tienda, huchas…) nunca llevan llave.
        assertNull(Llaves.llave(Collections.singletonList(video(5, "TIENDA", true, false, false)), "TIENDA"));
    }

    @Test
    public void pendientesSonLasLlavesDesbloqueadasYLosRecomendados() {
        Dto.Video presupuesto = video(13, "PRESUPUESTO", true, false, false);
        Dto.Video prestamo = video(27, "PRESTAMOS", true, false, false);
        Dto.Video tienda = video(5, "TIENDA", true, false, false);
        Dto.Video recomendado = video(7, "HUCHA_META", true, true, false);
        recomendado.recomendado = true;
        List<Dto.Video> pendientes = Llaves.pendientes(Arrays.asList(presupuesto, prestamo, tienda, recomendado),
                Arrays.asList(mecanica("PRESUPUESTO", "DESBLOQUEADA"), mecanica("PRESTAMOS", "BLOQUEADA")));
        assertEquals(Arrays.asList(presupuesto, recomendado), pendientes);
        assertEquals(0, Llaves.pendientes(null, null).size());
    }

    @Test
    public void cadaLlaveAbreSuPantalla() {
        for (String codigo : Llaves.CON_LLAVE) {
            assertEquals(true, Llaves.pantalla(codigo) != null && Llaves.nombre(codigo) != 0);
        }
        assertNull(Llaves.pantalla("TIENDA"));
    }
}
