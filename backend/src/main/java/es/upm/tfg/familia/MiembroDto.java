package es.upm.tfg.familia;

/** Esquema {@code Miembro}. Nunca incluye correo, hashes ni datos de acceso. */
public record MiembroDto(long id, Rol rol, String nombre, String avatar, Integer anioNacimiento, int nivel,
        Integer etapa, Apariencia apariencia) {

    /** Esquema {@code Apariencia}: los adornos equipados (códigos), o null si no lleva de ese tipo. */
    public record Apariencia(String color, String marco, String titulo, String emblema) {
    }

    public static MiembroDto de(Miembro m, Integer etapa) {
        return new MiembroDto(m.getId(), m.getRol(), m.getNombre(), m.getAvatar(),
                m.getAnioNacimiento() == null ? null : m.getAnioNacimiento().intValue(),
                m.getNivel(), etapa, new Apariencia(m.getColor(), m.getMarco(), m.getTitulo(), m.getEmblema()));
    }
}
