package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.List;

/**
 * Qué mecánicas bloqueadas enseña la app al hijo. Las que se abren pronto (como mucho tres niveles
 * por encima del suyo, en su etapa o la siguiente) se ven con un candado y el texto de cuándo se
 * abren, para que sepa qué le espera; las lejanas no se muestran, porque una lista larga de cosas
 * que no puede usar abruma más que motiva. Las que han desactivado los padres tampoco.
 */
public final class Desbloqueos {

    /** Cuántos niveles por encima del actual se considera "cerca". */
    public static final int NIVELES_A_LA_VISTA = 3;

    private Desbloqueos() {
    }

    /** La mecánica con ese código, o null si la lista aún no ha llegado o no la trae. */
    public static Dto.MecanicaMiembro buscar(List<Dto.MecanicaMiembro> mecanicas, String codigo) {
        if (mecanicas != null) {
            for (Dto.MecanicaMiembro m : mecanicas) {
                if (m.codigo.equals(codigo)) {
                    return m;
                }
            }
        }
        return null;
    }

    /** Bloqueada, sin desactivar por los padres y a pocos niveles: se enseña con candado. */
    public static boolean cercana(Dto.MecanicaMiembro m, int nivel, int etapa) {
        return "BLOQUEADA".equals(m.estado)
                && !"DESACTIVADA".equals(m.ajuste)
                && m.nivelMinimo <= nivel + NIVELES_A_LA_VISTA
                && m.etapa <= etapa + 1;
    }

    /** Las cercanas, en el orden en que se desbloquean (el del servidor). */
    public static List<Dto.MecanicaMiembro> proximas(List<Dto.MecanicaMiembro> mecanicas, int nivel, int etapa) {
        List<Dto.MecanicaMiembro> resultado = new ArrayList<>();
        if (mecanicas != null) {
            for (Dto.MecanicaMiembro m : mecanicas) {
                if (cercana(m, nivel, etapa)) {
                    resultado.add(m);
                }
            }
        }
        return resultado;
    }
}
