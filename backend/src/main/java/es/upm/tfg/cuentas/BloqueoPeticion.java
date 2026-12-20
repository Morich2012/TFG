package es.upm.tfg.cuentas;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** Cuerpo de {@code bloquearHucha}: hasta cuándo (RF-20). */
public record BloqueoPeticion(@NotNull LocalDate hasta) {
}
