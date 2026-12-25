package es.upm.tfg.tienda;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Cuerpo de {@code POST /compras}. {@code precioEsperado} es el precio que vio el hijo: si ha
 * cambiado mientras tanto, la compra se rechaza para que no pague más de lo que creía.
 */
public record CompraPeticion(@NotNull @Positive Long recompensaId, @Positive Long precioEsperado, Boolean pack) {

    /** Comprar el pack de la recompensa en vez de una unidad (mecánica COMPARAR_PRECIOS). */
    boolean esPack() {
        return Boolean.TRUE.equals(pack);
    }
}
