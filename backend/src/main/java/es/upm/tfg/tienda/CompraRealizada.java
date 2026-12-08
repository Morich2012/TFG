package es.upm.tfg.tienda;

/**
 * Evento COMPRA_REALIZADA: se publica en la misma transacción que el cobro. En la iteración 4 lo
 * escucharán el presupuesto semanal, los logros y el aviso a los adultos.
 */
public record CompraRealizada(long familiaId, long compraId, long hijoId, long recompensaId, long precio,
        long categoriaId, long movimientoId) {
}
