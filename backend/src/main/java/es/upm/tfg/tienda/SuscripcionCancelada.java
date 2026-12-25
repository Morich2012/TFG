package es.upm.tfg.tienda;

/** Evento: un hijo se ha dado de baja de una suscripción que ya había pagado. Lo escucha el logro «Sin ataduras». */
public record SuscripcionCancelada(long familiaId, long hijoId, long suscripcionId) {
}
