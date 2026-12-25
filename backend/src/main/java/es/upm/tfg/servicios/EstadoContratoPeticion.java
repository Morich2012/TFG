package es.upm.tfg.servicios;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Esquema {@code EstadoContrato}: HECHO (el hijo), PAGADO o CANCELADO (un adulto). */
public record EstadoContratoPeticion(@NotNull @Pattern(regexp = "HECHO|PAGADO|CANCELADO") String estado) {
}
