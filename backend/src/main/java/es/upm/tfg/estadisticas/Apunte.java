package es.upm.tfg.estadisticas;

import java.time.Instant;

/**
 * Un movimiento visto desde un hijo: de qué lado sale y a qué lado llega. Si es una corrección,
 * {@code tipoCorregido} y {@code categoriaCorregida} son los del movimiento que anula.
 */
record Apunte(Instant creadoEn, long cantidad, Lado origen, Lado destino, String tipo, Long categoriaId,
        String tipoCorregido, Long categoriaCorregida) {

    /** Sus cuentas (monedero o huchas) o cualquier otra (el banco de la familia, un hermano). */
    enum Lado {
        MONEDERO, HUCHA, FUERA
    }

    boolean entra() {
        return origen == Lado.FUERA && destino != Lado.FUERA;
    }

    boolean sale() {
        return origen != Lado.FUERA && destino == Lado.FUERA;
    }
}
