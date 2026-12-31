package es.upm.tfg.tienda;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import es.upm.tfg.comun.ErrorApi;

/**
 * Conversión entre monedas y euros con el tipo de la familia ({@code monedas_por_euro}, RF-35).
 * Solo se aceptan cantidades que salgan exactas: la app no redondea dinero a escondidas.
 */
@Component
public class TipoDeCambio {

    private final JdbcClient jdbc;

    public TipoDeCambio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public int monedasPorEuro(long familiaId) {
        return jdbc.sql("SELECT monedas_por_euro FROM familia WHERE id = ?").param(familiaId)
                .query(Integer.class).single();
    }

    /** Monedas que valen esos euros, o 400 si no sale un número entero de monedas. */
    public static long aMonedas(BigDecimal euros, int monedasPorEuro) {
        BigDecimal monedas = euros.multiply(BigDecimal.valueOf(monedasPorEuro)).stripTrailingZeros();
        if (monedas.scale() > 0) {
            throw ErrorApi.datosInvalidos("Con " + monedasPorEuro + " bellotas por euro, " + euros.toPlainString()
                    + " € no son bellotas exactas");
        }
        return monedas.longValueExact();
    }

    public static boolean centimosExactos(long monedas, int monedasPorEuro) {
        return monedas * 100 % monedasPorEuro == 0;
    }

    public static long aCentimos(long monedas, int monedasPorEuro) {
        return monedas * 100 / monedasPorEuro;
    }

    public static BigDecimal aEuros(long monedas, int monedasPorEuro) {
        return BigDecimal.valueOf(monedas).divide(BigDecimal.valueOf(monedasPorEuro), 2, RoundingMode.HALF_EVEN);
    }

    /** La cantidad válida más cercana: múltiplo de monedasPorEuro / mcd(monedasPorEuro, 100). */
    public static long cantidadValidaCercana(long monedas, int monedasPorEuro) {
        long paso = monedasPorEuro / mcd(monedasPorEuro, 100);
        long abajo = monedas / paso * paso;
        return abajo == 0 ? paso : (monedas - abajo <= abajo + paso - monedas ? abajo : abajo + paso);
    }

    private static long mcd(long a, long b) {
        return b == 0 ? a : mcd(b, a % b);
    }
}
