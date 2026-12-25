package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class AvisosTest {

    private static Dto.Aviso aviso(String clave, String cuando) {
        Dto.Aviso a = new Dto.Aviso();
        a.clave = clave;
        a.cuando = cuando;
        return a;
    }

    @Test
    public void nuevosRecordarYUltimo() {
        List<Dto.Aviso> avisos = Arrays.asList(aviso("mov1", "2026-12-26T10:00:00Z"), aviso("mov2", "2026-12-26T11:00:00+01:00"),
                aviso("mov3", "2026-12-26T10:30:00Z"));
        List<Dto.Aviso> nuevos = Avisos.nuevos(avisos, Arrays.asList("mov1"));
        assertEquals(2, nuevos.size());
        assertEquals("mov2", nuevos.get(0).clave);
        assertEquals("2026-12-26T10:30:00Z", Avisos.ultimo(avisos, "2026-12-26T09:00:00Z"));
        assertEquals("2026-12-26T09:00:00Z", Avisos.ultimo(new ArrayList<>(), "2026-12-26T09:00:00Z"));
        List<String> muchas = new ArrayList<>();
        for (int i = 0; i < Avisos.RECORDAR; i++) {
            muchas.add("x" + i);
        }
        Set<String> recordadas = Avisos.recordar(muchas, nuevos);
        assertEquals(Avisos.RECORDAR, recordadas.size());
        assertEquals(true, recordadas.contains("mov3"));
        assertEquals(false, recordadas.contains("x0"));
    }
}
