package es.upm.tfg.cuentas;

import java.time.LocalDate;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Esquema {@code HuchaCambios}: solo cambian los campos que vienen. */
public record HuchaCambios(
        @Size(min = 1, max = 60) String nombre,
        @Positive Long meta,
        LocalDate fechaObjetivo,
        @Size(min = 1, max = 40) String icono) {

    boolean vacio() {
        return nombre == null && meta == null && fechaObjetivo == null && icono == null;
    }
}
