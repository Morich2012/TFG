package es.upm.tfg.tienda;

import java.time.LocalDate;

/**
 * Esquema {@code Comparacion}: la del día. {@code correcta} (A o B) solo viene cuando ya ha
 * respondido, para que no se la pueda saber antes.
 */
public record ComparacionDto(long id, LocalDate dia, String producto, Oferta a, Oferta b, String respuesta,
        Boolean acertada, String correcta) {

    /** {@code unidades} de producto por {@code precio} monedas. */
    public record Oferta(int unidades, long precio) {
    }
}
