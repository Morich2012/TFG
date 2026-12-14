package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;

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
}
