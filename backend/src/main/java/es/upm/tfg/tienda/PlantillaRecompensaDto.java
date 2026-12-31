package es.upm.tfg.tienda;

import java.math.BigDecimal;

/**
 * Esquema {@code PlantillaRecompensa} (RF-37). {@code precioEuros} solo viene en las de dinero real:
 * su precio en monedas depende del tipo de cambio de cada familia, así que la app lo calcula con él
 * (o envía {@code precioEuros} al crear la recompensa). {@code propia}: la ha añadido la familia (V28).
 */
public record PlantillaRecompensaDto(long id, String nombre, TipoRecompensa tipo, long categoriaId, long precioSugerido,
        BigDecimal precioEuros, String icono, boolean propia) {
}
