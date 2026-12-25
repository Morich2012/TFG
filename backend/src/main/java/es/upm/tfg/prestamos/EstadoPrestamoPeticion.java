package es.upm.tfg.prestamos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Esquema {@code EstadoPrestamoPeticion}. ACEPTADO o RECHAZADO (el hermano que presta), ACTIVO o
 * RECHAZADO (un adulto), CANCELADO (quien lo pidió, antes de que se active) y DEVUELTO (quien lo
 * pidió, para devolverlo antes de la fecha).
 */
public record EstadoPrestamoPeticion(
        @NotNull @Pattern(regexp = "ACEPTADO|RECHAZADO|ACTIVO|CANCELADO|DEVUELTO") String estado) {
}
