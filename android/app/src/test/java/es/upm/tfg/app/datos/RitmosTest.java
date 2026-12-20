package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class RitmosTest {

    private static Dto.ReglaPaga paga(long cantidad, String periodicidad, Integer porcentaje, Long hucha) {
        Dto.ReglaPaga p = new Dto.ReglaPaga();
        p.cantidad = cantidad;
        p.periodicidad = periodicidad;
        p.porcentajeAhorro = porcentaje;
        p.huchaDestinoId = hucha;
        p.activa = true;
        return p;
    }

    private static Dto.Movimiento mov(String tipo, String sentido, long cantidad) {
        Dto.Movimiento m = new Dto.Movimiento();
        m.tipo = tipo;
        m.sentido = sentido;
        m.cantidad = cantidad;
        return m;
    }

    @Test
    public void laPagaQueVaALaHuchaMandaSobreElHistorial() {
        Dto.ReglaPaga p = paga(20, "SEMANAL", 30, 7L);
        assertTrue(Ritmos.dePaga(p, 7));
        assertEquals(6.0, Ritmos.semanal(p, 7, Collections.singletonList(mov("AHORRO", "ENTRADA", 100))), 1e-9);
    }

    @Test
    public void laPagaMensualSePasaASemanas() {
        assertEquals(52 * 12 / 52.0, Ritmos.semanal(paga(104, "MENSUAL", 50, 7L), 7, null), 1e-9);
    }

    @Test
    public void unaPagaAOtraHuchaNoCuenta() {
        Dto.ReglaPaga p = paga(20, "SEMANAL", 30, 8L);
        assertFalse(Ritmos.dePaga(p, 7));
        assertEquals(5.0, Ritmos.semanal(p, 7, Collections.singletonList(mov("AHORRO", "ENTRADA", 20))), 1e-9);
    }

    @Test
    public void elRitmoRealDescuentaLoSacadoYNoCuentaElInteres() {
        assertEquals(6.0, Ritmos.semanal(null, 7, Arrays.asList(mov("AHORRO", "ENTRADA", 30),
                mov("RETIRADA_HUCHA", "SALIDA", 6), mov("INTERES", "ENTRADA", 50))), 1e-9);
        assertEquals(0.0, Ritmos.semanal(null, 7, Collections.singletonList(mov("RETIRADA_HUCHA", "SALIDA", 6))), 1e-9);
    }

    @Test
    public void semanasHastaLaMeta() {
        assertEquals(4, Ritmos.semanasHasta(20, 6));
        assertEquals(0, Ritmos.semanasHasta(0, 6));
        assertEquals(-1, Ritmos.semanasHasta(20, 0));
    }
}
