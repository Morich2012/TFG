package es.upm.tfg.clan;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Esquema {@code Megahucha}: la meta común de la familia. {@code existe} es false hasta que un adulto
 * la crea (y después de usarla, hasta crear otra). {@code llenaEn} es null mientras falta.
 */
public record MegahuchaDto(boolean existe, String nombre, long meta, long saldo, OffsetDateTime llenaEn,
        List<Aportacion> aportaciones) {

    /**
     * Lo que ha puesto cada miembro en esta megahucha. {@code respaldada}: es un adulto, que pone
     * bellotas nuevas del banco respaldadas por su dinero (V28).
     */
    public record Aportacion(long miembroId, String nombre, long total, boolean respaldada) {
    }
}
