package es.upm.tfg.cuentas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Cuerpo de {@code POST /huchas/{huchaId}/retiradas}. {@code renunciarBonificacion} permite sacar
 * dinero de una hucha bloqueada perdiendo el premio por esperar (RF-20).
 */
public record RetiradaPeticion(@NotNull @Positive Long cantidad, Boolean renunciarBonificacion) {

    boolean renuncia() {
        return Boolean.TRUE.equals(renunciarBonificacion);
    }
}
