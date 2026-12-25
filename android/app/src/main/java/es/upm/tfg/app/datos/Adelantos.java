package es.upm.tfg.app.datos;

/**
 * Las cuentas del adelanto de paga, iguales que en el servidor (ServicioAdelantos): como mucho la
 * mitad de la paga y una comisión del 10 % redondeada hacia arriba.
 */
public final class Adelantos {

    public static final int COMISION_PORCENTAJE = 10;
    public static final int MAXIMO_PORCENTAJE = 50;

    private Adelantos() {
    }

    public static long maximo(long paga) {
        return paga * MAXIMO_PORCENTAJE / 100;
    }

    public static long comision(long cantidad) {
        return (cantidad * COMISION_PORCENTAJE + 99) / 100;
    }

    /** Lo que llegará de la próxima paga si se adelantan {@code cantidad} monedas. */
    public static long pagaQueQueda(long paga, long cantidad) {
        return paga - cantidad - comision(cantidad);
    }
}
