package es.upm.tfg.app.ui;

/**
 * Un valor que la vista debe usar una sola vez (un diálogo tras comprar, por ejemplo), aunque la
 * actividad se vuelva a crear al girar el móvil y vuelva a observar el LiveData.
 */
final class UnaVez<T> {

    private final T valor;
    private boolean usado;

    UnaVez(T valor) {
        this.valor = valor;
    }

    /** El valor la primera vez; después, null. */
    T tomar() {
        if (usado) {
            return null;
        }
        usado = true;
        return valor;
    }
}
