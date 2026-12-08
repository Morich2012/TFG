package es.upm.tfg.tienda;

import java.time.OffsetDateTime;

/** Esquema {@code PrecioHistorico}: cada precio que ha tenido una recompensa y por qué cambió. */
public record PrecioHistoricoDto(OffsetDateTime desde, long precio, String motivo) {
}
