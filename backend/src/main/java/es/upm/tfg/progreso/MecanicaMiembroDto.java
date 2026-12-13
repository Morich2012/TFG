package es.upm.tfg.progreso;

/**
 * Esquema {@code MecanicaMiembro}: una mecánica del catálogo y cómo está para un miembro.
 * {@code desbloqueo} explica a un niño cuándo podrá usarla («Se desbloquea en el nivel 5»).
 */
public record MecanicaMiembroDto(String codigo, String nombre, String concepto, String areaPisa, int etapa,
        int nivelMinimo, EstadoMecanica estado, AjusteMecanica ajuste, String desbloqueo) {

    public enum EstadoMecanica {
        DESBLOQUEADA,
        BLOQUEADA,
        /** Está en el catálogo pero aún no está hecha en la app. */
        NO_DISPONIBLE
    }

    /** Lo que han decidido los padres: nada (AUTOMATICA), adelantarla o desactivarla (RF-34). */
    public enum AjusteMecanica {
        ACTIVADA,
        DESACTIVADA,
        AUTOMATICA
    }
}
