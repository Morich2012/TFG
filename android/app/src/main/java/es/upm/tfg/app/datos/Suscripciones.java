package es.upm.tfg.app.datos;

/** Lo que suma un gasto semanal, con las mismas cuentas que el servidor (ServicioSuscripciones). */
public final class Suscripciones {

    private Suscripciones() {
    }

    /** 52 semanas entre 12 meses, redondeado. */
    public static long alMes(long semanal) {
        return Math.round(semanal * 52 / 12.0);
    }

    public static long alAnio(long semanal) {
        return semanal * 52;
    }
}
