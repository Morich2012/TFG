package es.upm.tfg.retos;

import java.util.Set;

/**
 * Los 8 tipos de reto (RF-24): todos se comprueban con el libro contable al cerrar la semana. Cada
 * uno dice si necesita un objetivo, una categoría y qué mecánica tiene que usar ya el hijo.
 */
public enum TipoReto {
    /** Meter al menos {@code objetivo} monedas en las huchas (lo metido menos lo sacado). */
    AHORRAR_CANTIDAD(true, Categoria.NO, "HUCHA_META"),
    /** Al menos {@code objetivo} tareas aprobadas en la semana. */
    COMPLETAR_TAREAS(true, Categoria.NO, null),
    /** Terminar la semana dentro de su presupuesto. */
    CUMPLIR_PRESUPUESTO(false, Categoria.NO, "PRESUPUESTO"),
    /** No gastar nada en una categoría. */
    NO_GASTAR_EN_CATEGORIA(false, Categoria.SI, "TIENDA"),
    /** Guardar al menos el {@code objetivo} % de lo que gana (tasa de ahorro). */
    TASA_AHORRO(true, Categoria.NO, null),
    /** No sacar nada de las huchas. */
    NO_TOCAR_HUCHA(false, Categoria.NO, "HUCHA_META"),
    /** Que el monedero no baje nunca de {@code objetivo} monedas. */
    SALDO_MINIMO(true, Categoria.NO, null),
    /** Gastar menos que la semana anterior, en una categoría o en total. */
    GASTAR_MENOS(false, Categoria.OPCIONAL, "TIENDA");

    enum Categoria { SI, NO, OPCIONAL }

    final boolean conObjetivo;
    final Categoria categoria;
    /** La mecánica que tiene que tener el hijo para que el reto tenga sentido, o null. */
    final String mecanica;

    TipoReto(boolean conObjetivo, Categoria categoria, String mecanica) {
        this.conObjetivo = conObjetivo;
        this.categoria = categoria;
        this.mecanica = mecanica;
    }

    static final Set<EstadoReto> ABIERTOS = Set.of(EstadoReto.PROPUESTO, EstadoReto.ACEPTADO);
}
