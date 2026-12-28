package es.upm.tfg.tienda;

import java.math.BigDecimal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Esquema {@code RecompensaPeticion} (RF-14, RF-35): precio en monedas o en euros, uno de los dos.
 * Los euros se convierten con el tipo de cambio de la familia. {@code plantillaId} solo aporta el icono.
 */
public record RecompensaPeticion(
        @NotBlank @Size(max = 80) String nombre,
        @Size(max = 500) String descripcion,
        @NotNull TipoRecompensa tipo,
        @NotNull @Positive Long categoriaId,
        @Positive Long precio,
        @DecimalMin(value = "0.01") @Digits(integer = 6, fraction = 2) BigDecimal precioEuros,
        @PositiveOrZero Integer existencias,
        @Size(min = 1, max = 40) String icono,
        @Positive Long plantillaId,
        Boolean suscripcion,
        @Min(2) @Max(100) Integer packUnidades,
        @Positive Long packPrecio) {

    @AssertTrue(message = "un pack necesita unidades y precio")
    public boolean isPackCompleto() {
        return (packUnidades == null) == (packPrecio == null);
    }

    @AssertTrue(message = "indica el precio en bellotas o en euros, pero no los dos")
    public boolean isUnSoloPrecio() {
        return (precio == null) != (precioEuros == null);
    }
}
