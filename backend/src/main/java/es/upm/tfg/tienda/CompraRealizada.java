package es.upm.tfg.tienda;

/**
 * Evento COMPRA_REALIZADA: se publica en la misma transacción que el cobro. Lo
 * escuchan los logros; el presupuesto semanal y el aviso a los adultos lo harán más adelante.
 */
public record CompraRealizada(long familiaId, long compraId, long hijoId, long recompensaId, long precio,
        long categoriaId, long movimientoId) {
}
