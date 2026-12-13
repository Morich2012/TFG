package es.upm.tfg.progreso;

/**
 * Experiencia necesaria para cada nivel (RF-22): para llegar al nivel n hacen falta en total
 * 50·n·(n−1) puntos, es decir, 100 para el nivel 2, 1.000 para el 5 y 4.500 para el 10. Cada nivel
 * cuesta 100 puntos más que el anterior, así que al principio se sube rápido (y se desbloquean las
 * primeras mecánicas) y después hace falta constancia.
 */
public final class CurvaNiveles {

    private CurvaNiveles() {
    }

    /** Experiencia total con la que se empieza el nivel {@code nivel} (1 o más). */
    public static int experienciaPara(int nivel) {
        if (nivel < 1) {
            throw new IllegalArgumentException("El nivel empieza en 1");
        }
        return Math.multiplyExact(50 * nivel, nivel - 1);
    }

    /** Nivel que corresponde a una experiencia total. */
    public static int nivelDe(int experiencia) {
        int nivel = 1;
        while (experienciaPara(nivel + 1) <= experiencia) {
            nivel++;
        }
        return nivel;
    }
}
