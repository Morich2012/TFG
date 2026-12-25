package es.upm.tfg.tienda;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Esquema {@code Suscripcion}. {@code precioSemanal} es el precio actual de la recompensa;
 * {@code alMes} y {@code alAnio} lo multiplican para que se vea lo que suma un gasto pequeño que
 * se repite. {@code gastado} es lo que lleva pagado.
 */
public record SuscripcionDto(long id, long hijoId, long recompensaId, String nombreRecompensa, long precioSemanal,
        long alMes, long alAnio, String estado, LocalDate proximoCobro, OffsetDateTime creadaEn, int cobros,
        long gastado) {
}
