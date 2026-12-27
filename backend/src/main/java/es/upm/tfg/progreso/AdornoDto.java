package es.upm.tfg.progreso;

/**
 * Esquema {@code Adorno}: un color, marco, título o emblema del catálogo y si el miembro ya lo tiene.
 * Se gana con {@code nivelMinimo} o con el logro {@code logro} (su nombre), nunca con los dos.
 */
public record AdornoDto(String codigo, String tipo, String nombre, Integer nivelMinimo, String logro,
        boolean desbloqueado, boolean equipado) {
}
