package es.upm.tfg.cuentas;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Esquema {@code Cuenta}. {@code saldoEuros} es solo informativo: se calcula con el tipo de cambio
 * de la familia y nunca se usa para operar (RNF-07). Meta, fecha, bloqueo e interés solo valen para huchas;
 * {@code causa}, solo para las solidarias.
 */
public record CuentaDto(long id, TipoCuenta tipo, String nombre, long saldo, Long titularId, String icono,
        Long meta, LocalDate fechaObjetivo, LocalDate bloqueadaHasta, Long bonificacionPrometida,
        BigDecimal progresoMeta, long interesGenerado, BigDecimal saldoEuros, String causa) {
}
