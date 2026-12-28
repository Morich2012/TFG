package es.upm.tfg.tienda;

import java.math.BigDecimal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PATCH /recompensas/{recompensaId}}: solo cambian los campos que vienen. Un
 * cambio de precio queda en el historial (motivo EDICION). Las compras ya hechas conservan el
 * precio que se pagó.
 */
public record RecompensaCambios(
        @Size(min = 1, max = 80) String nombre,
        @Size(max = 500) String descripcion,
        TipoRecompensa tipo,
        @Positive Long categoriaId,
        @Positive Long precio,
        @DecimalMin(value = "0.01") @Digits(integer = 6, fraction = 2) BigDecimal precioEuros,
        @PositiveOrZero Integer existencias,
        @Size(min = 1, max = 40) String icono,
        Boolean suscripcion,
        @Min(2) @Max(100) Integer packUnidades,
        @Positive Long packPrecio) {

    @AssertTrue(message = "un pack necesita unidades y precio")
    public boolean isPackCompleto() {
        return (packUnidades == null) == (packPrecio == null);
    }

    @AssertTrue(message = "indica el precio en bellotas o en euros, pero no los dos")
    public boolean isUnSoloPrecio() {
        return precio == null || precioEuros == null;
    }

    boolean vacio() {
        return nombre == null && descripcion == null && tipo == null && categoriaId == null && precio == null
                && precioEuros == null && existencias == null && icono == null && suscripcion == null
                && packUnidades == null;
    }
}
