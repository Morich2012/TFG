package es.upm.tfg.bote;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Esquema {@code Bote}: el bote común de la familia. {@code configurado} es false hasta que un
 * adulto lo crea; entonces no se retiene nada.
 */
public record BoteDto(boolean configurado, String nombre, int porcentaje, Long meta, long saldo, long totalAportado,
        List<Aportacion> aportaciones, List<Gasto> gastos) {

    /** Lo que ha aportado cada hijo desde el principio. */
    public record Aportacion(long miembroId, String nombre, long total) {
    }

    public record Gasto(long movimientoId, String concepto, long importe, OffsetDateTime fecha) {
    }
}
