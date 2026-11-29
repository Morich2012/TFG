package es.upm.tfg.app.ui;

import es.upm.tfg.app.datos.ErrorApi;

/**
 * Error de una acción (aprobar, entregar...) que se muestra una sola vez como Toast. Lleva una
 * marca para no repetirlo cuando la actividad se vuelve a crear al girar el móvil.
 */
final class Aviso {

    private final ErrorApi error;
    private boolean mostrado;

    Aviso(ErrorApi error) {
        this.error = error;
    }

    /** El error si aún no se ha mostrado, o null. */
    ErrorApi tomar() {
        if (mostrado) {
            return null;
        }
        mostrado = true;
        return error;
    }
}
