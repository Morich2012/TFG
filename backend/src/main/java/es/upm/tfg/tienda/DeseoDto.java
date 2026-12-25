package es.upm.tfg.tienda;

import java.time.OffsetDateTime;

/**
 * Esquema {@code Deseo}: algo de la tienda que el hijo ha apuntado en su lista. {@code disponible} es
 * true cuando ya ha pasado la espera y puede comprarlo; {@code precioActual}, lo que cuesta hoy
 * (puede haber subido con la inflación o la demanda).
 */
public record DeseoDto(long id, long hijoId, long recompensaId, String nombreRecompensa, long precioApuntado,
        long precioActual, OffsetDateTime creadoEn, OffsetDateTime disponibleEn, boolean disponible, String estado,
        Long compraId) {
}
