package es.upm.tfg.avisos;

import java.time.OffsetDateTime;

/**
 * Esquema {@code Aviso}: algo que ha pasado y conviene contar con una notificación. {@code clave}
 * es única (tipo y id), para que la app no avise dos veces de lo mismo.
 */
public record AvisoDto(String clave, String tipo, String titulo, String texto, OffsetDateTime cuando) {
}
