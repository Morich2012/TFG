package es.upm.tfg.tienda;

import java.time.OffsetDateTime;

/**
 * Esquema {@code Compra}. {@code saldoRestante} y {@code mensajeCosteOportunidad} solo vienen en la
 * respuesta de la compra: es el momento de enseñar qué más se podría haber hecho con ese dinero.
 */
public record CompraDto(long id, long recompensaId, String nombreRecompensa, long hijoId, long precioPagado,
        EstadoCompra estado, OffsetDateTime pedidaEn, OffsetDateTime resueltaEn, Long pagoPendienteId,
        Long saldoRestante, String mensajeCosteOportunidad, int unidades) {

    CompraDto conMensaje(long saldo, String mensaje) {
        return new CompraDto(id, recompensaId, nombreRecompensa, hijoId, precioPagado, estado, pedidaEn, resueltaEn,
                pagoPendienteId, saldo, mensaje, unidades);
    }
}
