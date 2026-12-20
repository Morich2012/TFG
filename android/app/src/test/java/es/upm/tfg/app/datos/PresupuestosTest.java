package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class PresupuestosTest {

    private static Dto.Presupuesto presupuesto(long limite, long gastado) {
        Dto.Categoria chuches = new Dto.Categoria();
        chuches.id = 7;
        chuches.nombre = "Chuches";
        Dto.Presupuesto p = new Dto.Presupuesto();
        p.partidas.add(new Dto.PartidaPresupuesto(chuches, limite, gastado));
        return p;
    }

    @Test
    public void avisaAlLlegarAlOchentaYAlPasarse() {
        Dto.Presupuesto p = presupuesto(50, 20);
        assertEquals(Presupuestos.Aviso.NINGUNO, Presupuestos.alComprar(p, 7, 19));
        assertEquals(Presupuestos.Aviso.QUEDA_POCO, Presupuestos.alComprar(p, 7, 20));
        assertEquals(Presupuestos.Aviso.QUEDA_POCO, Presupuestos.alComprar(p, 7, 30));
        assertEquals(Presupuestos.Aviso.SE_PASA, Presupuestos.alComprar(p, 7, 31));
    }

    @Test
    public void sinPartidaOSinPresupuesto() {
        Dto.Presupuesto p = presupuesto(50, 0);
        assertEquals(Presupuestos.Aviso.SIN_PARTIDA, Presupuestos.alComprar(p, 8, 1));
        assertEquals(Presupuestos.Aviso.NINGUNO, Presupuestos.alComprar(null, 7, 100));
        p.cerrado = true;
        assertEquals(Presupuestos.Aviso.NINGUNO, Presupuestos.alComprar(p, 8, 1));
        // Límite 0: cualquier gasto se pasa.
        assertEquals(Presupuestos.Aviso.SE_PASA, Presupuestos.alComprar(presupuesto(0, 0), 7, 1));
    }

    @Test
    public void barraYTotal() {
        assertEquals(40, Presupuestos.barra(presupuesto(50, 20).partidas.get(0)));
        assertEquals(100, Presupuestos.barra(presupuesto(50, 80).partidas.get(0)));
        assertEquals(100, Presupuestos.barra(presupuesto(0, 5).partidas.get(0)));
        assertEquals(0, Presupuestos.barra(presupuesto(0, 0).partidas.get(0)));
        assertEquals(50, Presupuestos.total(presupuesto(50, 20)));
        assertEquals(LocalDate.of(2026, 12, 14), Presupuestos.lunes(LocalDate.of(2026, 12, 20)));
        assertEquals(LocalDate.of(2026, 12, 14), Presupuestos.lunes(LocalDate.of(2026, 12, 14)));
    }

    private static Dto.Categoria categoria(long id, String nombre) {
        Dto.Categoria c = new Dto.Categoria();
        c.id = id;
        c.nombre = nombre;
        return c;
    }

    @Test
    public void pagaSemanalSinLaParteDeAhorro() {
        assertEquals(0, Presupuestos.pagaSemanal(null));
        Dto.ReglaPaga semanal = new Dto.ReglaPaga(50, "SEMANAL", 6, 20, 4L);
        assertEquals(40, Presupuestos.pagaSemanal(semanal));
        Dto.ReglaPaga mensual = new Dto.ReglaPaga(200, "MENSUAL", 1, 0, null);
        assertEquals(46, Presupuestos.pagaSemanal(mensual)); // 200 * 12 / 52 = 46,15
        semanal.activa = false;
        assertEquals(0, Presupuestos.pagaSemanal(semanal));
    }

    @Test
    public void consejoAlRepartir() {
        Map<Long, Long> limites = new HashMap<>();
        assertEquals(Presupuestos.TipoConsejo.NADA, Presupuestos.consejo(40, limites, null).tipo);
        limites.put(7L, 30L);
        Presupuestos.Consejo sobra = Presupuestos.consejo(40, limites, null);
        assertEquals(Presupuestos.TipoConsejo.SOBRA, sobra.tipo);
        assertEquals(10, sobra.cantidad);
        limites.put(3L, 10L);
        assertEquals(Presupuestos.TipoConsejo.JUSTO, Presupuestos.consejo(40, limites, null).tipo);
        limites.put(3L, 15L);
        Presupuestos.Consejo pasa = Presupuestos.consejo(40, limites, null);
        assertEquals(Presupuestos.TipoConsejo.MAS_DE_LO_QUE_TIENE, pasa.tipo);
        assertEquals(5, pasa.cantidad);
        // Sin saber lo que tiene (base 0) no se habla de sobras ni de pasarse.
        assertEquals(Presupuestos.TipoConsejo.JUSTO, Presupuestos.consejo(0, limites, null).tipo);

        // La semana pasada gastó en Ocio y ahora no le deja nada: se lo recuerda.
        Dto.Presupuesto pasada = new Dto.Presupuesto();
        pasada.partidas.add(new Dto.PartidaPresupuesto(categoria(7, "Chuches"), 20, 18));
        pasada.partidas.add(new Dto.PartidaPresupuesto(categoria(5, "Ocio"), 10, 12));
        limites.put(3L, 10L);
        Presupuestos.Consejo olvida = Presupuestos.consejo(40, limites, pasada);
        assertEquals(Presupuestos.TipoConsejo.OLVIDA, olvida.tipo);
        assertEquals("Ocio", olvida.categoria.nombre);
    }

    @Test
    public void resumenDeLaSemanaYDias() {
        Dto.Presupuesto p = new Dto.Presupuesto();
        p.partidas.add(new Dto.PartidaPresupuesto(categoria(1, "Chuches"), 20, 18));
        p.partidas.add(new Dto.PartidaPresupuesto(categoria(2, "Ocio"), 10, 12));
        p.partidas.add(new Dto.PartidaPresupuesto(categoria(3, "Ropa"), 0, 30));
        Presupuestos.Resumen r = Presupuestos.resumen(p);
        assertEquals(1, r.cumplidos.size());
        assertEquals("Ropa", r.pasados.get(0).categoria.nombre); // el que más se pasó, primero
        assertEquals(60, Presupuestos.gastado(p));
        assertEquals(7, Presupuestos.diasQuedan(LocalDate.of(2026, 12, 21))); // lunes
        assertEquals(1, Presupuestos.diasQuedan(LocalDate.of(2026, 12, 20))); // domingo
        assertNull(Presupuestos.consejo(0, new HashMap<>(), null).categoria);
    }
}
