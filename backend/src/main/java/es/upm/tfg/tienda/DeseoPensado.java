package es.upm.tfg.tienda;

/** Evento: tras esperar, el hijo ha quitado un deseo de su lista. Lo escucha el logro «Me lo he pensado». */
public record DeseoPensado(long familiaId, long hijoId, long deseoId) {
}
