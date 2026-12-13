package es.upm.tfg.cuentas;

/** Evento HUCHA_CREADA: un hijo ha creado una hucha. Lo escucha el logro «Hucha estrenada» (RF-23). */
public record HuchaCreada(long familiaId, long huchaId, long hijoId) {
}
