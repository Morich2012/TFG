package es.upm.tfg.app.ui;

import es.upm.tfg.app.datos.ErrorApi;

/**
 * Junta varias llamadas lanzadas a la vez: cuando han respondido todas, avisa una sola vez con el
 * primer error (o null). Todas las respuestas llegan en el hilo principal, así que no hace falta
 * sincronizar.
 */
final class Espera {

    interface AlTerminar {
        void terminado(ErrorApi primerError);
    }

    private int pendientes;
    private ErrorApi primerError;
    private final AlTerminar alTerminar;

    Espera(int llamadas, AlTerminar alTerminar) {
        this.pendientes = llamadas;
        this.alTerminar = alTerminar;
    }

    void ok() {
        uno();
    }

    void error(ErrorApi e) {
        if (primerError == null) {
            primerError = e;
        }
        uno();
    }

    private void uno() {
        if (--pendientes == 0) {
            alTerminar.terminado(primerError);
        }
    }
}
