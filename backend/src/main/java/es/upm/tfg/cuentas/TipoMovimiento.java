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
    /** Del monedero del hijo al bote común (V19). */
    IMPUESTO,
    /** Del bote común al banco: la familia lo gasta (V19). */
    GASTO_COMUN,
    /** De un monedero a otro: un hermano presta a otro (V20). */
    PRESTAMO,
    /** De un monedero a otro: se devuelve lo prestado más los intereses (V20). */
    DEVOLUCION_PRESTAMO,
    /** Del monedero de un hijo a la megahucha del Clan (V25). */
    APORTACION_COMUN,
    /** De la megahucha al banco: la familia usa lo que ha juntado (V25). */
    USO_COMUN,
    /** Del banco al monedero: los padres premian un logro con bellotas (V27). */
    RECOMPENSA_LOGRO,
    /** Del banco a la megahucha: un adulto pone bellotas respaldadas por su dinero (V28). */
    APORTACION_RESPALDADA
}
