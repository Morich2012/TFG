package es.upm.tfg.tienda;

/**
 * Oferta y demanda (mecánica OFERTA_DEMANDA, concepto «precio y escasez»). Si una recompensa tiene
 * existencias limitadas y quedan pocas, cuesta un 20 % más (redondeado hacia arriba): lo escaso es
 * más caro. Agotada, no se vende hasta que un adulto reponga. Solo lo pagan los hijos que tienen
 * la mecánica; para los demás, y para los adultos, el precio es el de siempre.
 */
public final class Escasez {

    /** Con esta cantidad o menos (y más de 0) quedan «pocas». */
    public static final int POCAS = 2;
    public static final int RECARGO_PORCENTAJE = 20;

    private Escasez() {
    }

    public static boolean quedanPocas(Integer existencias) {
        return existencias != null && existencias > 0 && existencias <= POCAS;
    }

    /** ceil(base × 1,2) si quedan pocas; si no, la base. */
    public static long precio(long base, Integer existencias) {
        return quedanPocas(existencias) ? (base * (100 + RECARGO_PORCENTAJE) + 99) / 100 : base;
    }
}
