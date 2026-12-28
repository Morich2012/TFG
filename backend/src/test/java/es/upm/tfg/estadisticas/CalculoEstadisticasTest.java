package es.upm.tfg.estadisticas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import es.upm.tfg.estadisticas.Apunte.Lado;
import es.upm.tfg.estadisticas.EstadisticasDto.PuntoSaldo;

/** Cuentas de las estadísticas sin base de datos: periodos, devoluciones, correcciones y tasa de ahorro. */
class CalculoEstadisticasTest {

    private static final Instant T0 = Instant.parse("2026-12-07T00:00:00Z");
    private static final List<LocalDate> PERIODOS = List.of(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14));
    private static final List<Instant> FINALES = List.of(T0.plusSeconds(7 * 86400), T0.plusSeconds(14 * 86400));
    private static final long CHUCHES = 1L;

    private static Apunte apunte(int dia, long cantidad, Lado origen, Lado destino, String tipo, Long categoria) {
        return new Apunte(T0.plusSeconds(dia * 86400L), cantidad, origen, destino, tipo, categoria, null, null);
    }

    @Test
    void laSerieDaElSaldoAlFinalDeCadaPeriodo() {
        var r = CalculoEstadisticas.calcular(PERIODOS, FINALES, 10, 5, List.of(
                apunte(1, 100, Lado.FUERA, Lado.MONEDERO, "RECOMPENSA_TAREA", null),
                apunte(2, 30, Lado.MONEDERO, Lado.HUCHA, "AHORRO", null),
                apunte(9, 20, Lado.MONEDERO, Lado.FUERA, "COMPRA", CHUCHES)));

        assertThat(r.serie()).containsExactly(
                new PuntoSaldo(PERIODOS.get(0), 80, 35),
                new PuntoSaldo(PERIODOS.get(1), 60, 35));
        // Meter en la hucha no es ni ingreso ni gasto.
        assertThat(r.ingresos()).isEqualTo(Map.of("RECOMPENSA_TAREA", 100L));
        assertThat(r.gastos()).isEqualTo(Map.of(CHUCHES, 20L));
        assertThat(r.tasaAhorro()).isEqualTo(0.8);
    }

    @Test
    void loQueSaleSinCategoriaSeReparteSegunSuOrigen() {
        var r = CalculoEstadisticas.calcular(PERIODOS, FINALES, 0, 0, List.of(
                apunte(1, 100, Lado.FUERA, Lado.MONEDERO, "PAGA", null),
                apunte(2, 15, Lado.MONEDERO, Lado.FUERA, "TRANSFERENCIA", null),
                apunte(3, 5, Lado.MONEDERO, Lado.FUERA, "TRANSFERENCIA", null),
                apunte(4, 10, Lado.HUCHA, Lado.FUERA, "DONACION", null),
                apunte(5, 8, Lado.MONEDERO, Lado.FUERA, "COMPRA", CHUCHES)));

        assertThat(r.sinCategoria()).isEqualTo(Map.of("TRANSFERENCIA", 20L, "DONACION", 10L));
        // Los totales no cambian: lo de sin categoría sigue en la clave null.
        assertThat(r.gastos()).isEqualTo(java.util.Collections.unmodifiableMap(new java.util.HashMap<>() {{
            put(null, 30L);
            put(CHUCHES, 8L);
        }}));
    }

    @Test
    void unaDevolucionRestaDelGastoYUnaCorreccionAnulaElOriginal() {
        var r = CalculoEstadisticas.calcular(PERIODOS, FINALES, 0, 0, List.of(
                apunte(1, 100, Lado.FUERA, Lado.MONEDERO, "PAGA", null),
                apunte(1, 50, Lado.FUERA, Lado.MONEDERO, "RECOMPENSA_TAREA", null),
                apunte(2, 40, Lado.MONEDERO, Lado.FUERA, "COMPRA", CHUCHES),
                apunte(3, 40, Lado.FUERA, Lado.MONEDERO, "DEVOLUCION_COMPRA", CHUCHES),
                apunte(4, 10, Lado.MONEDERO, Lado.FUERA, "COMPRA", CHUCHES),
                // Corrige la tarea: el dinero vuelve al banco.
                new Apunte(T0.plusSeconds(5 * 86400), 50, Lado.MONEDERO, Lado.FUERA, "CORRECCION", null,
                        "RECOMPENSA_TAREA", null),
                apunte(6, 5, Lado.FUERA, Lado.HUCHA, "INTERES", null)));

        assertThat(r.ingresos()).isEqualTo(Map.of("PAGA", 100L, "INTERES", 5L));
        assertThat(r.gastos()).isEqualTo(Map.of(CHUCHES, 10L));
        assertThat(r.interes()).isEqualTo(5);
        assertThat(r.tasaAhorro()).isEqualTo(0.9048); // (105 − 10) / 105
        assertThat(r.serie().getLast()).isEqualTo(new PuntoSaldo(PERIODOS.get(1), 90, 5));
    }

    @Test
    void sinIngresosLaTasaEsCeroYSiGastaMasNoBajaDeCero() {
        assertThat(CalculoEstadisticas.calcular(PERIODOS, FINALES, 0, 0, List.of()).tasaAhorro()).isZero();
        var r = CalculoEstadisticas.calcular(PERIODOS, FINALES, 100, 0, List.of(
                apunte(1, 10, Lado.FUERA, Lado.MONEDERO, "PAGA", null),
                apunte(2, 60, Lado.MONEDERO, Lado.FUERA, "TRANSFERENCIA", null)));
        assertThat(r.tasaAhorro()).isZero();
        assertThat(r.gastos()).containsEntry(null, 60L);
    }
}
