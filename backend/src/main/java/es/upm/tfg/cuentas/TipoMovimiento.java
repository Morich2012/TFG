package es.upm.tfg.cuentas;

/** Tipos de movimiento del libro. El disparador movimiento_saldos comprueba el sentido de cada uno. */
public enum TipoMovimiento {
    RECOMPENSA_TAREA,
    PAGA,
    COMPRA,
    DEVOLUCION_COMPRA,
    AHORRO,
    RETIRADA_HUCHA,
    INTERES,
    BONIFICACION_BLOQUEO,
    CANJE_EUROS,
    TRANSFERENCIA,
    AJUSTE_MANUAL,
    CORRECCION,
    RECOMPENSA_RETO,
    /** De una hucha solidaria al banco: el adulto entrega los euros a la causa (V12). */
    DONACION,
    /** Del banco al monedero: parte de la próxima paga, que llegará rebajada (V14). */
    ADELANTO_PAGA,
    /** Del banco al monedero: el adulto paga un servicio que ofrecía el hijo (V16). */
    SERVICIO,
    IMPUESTO,
    GASTO_COMUN
}
