package es.upm.tfg.cuentas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Esquema {@code CantidadPeticion}: aportar a una hucha o canjear monedas. */
public record CantidadPeticion(@NotNull @Positive Long cantidad) {
}
