package es.upm.tfg.tienda;

import java.math.BigDecimal;

import es.upm.tfg.cuentas.CategoriaDto;

/** Esquema {@code Recompensa}. {@code precioEuros} es informativo; se paga siempre en monedas. */
public record RecompensaDto(long id, String nombre, String descripcion, TipoRecompensa tipo, CategoriaDto categoria,
        long precio, BigDecimal precioEuros, Integer existencias, String icono, boolean archivada,
        boolean suscripcion) {
}
