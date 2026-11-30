package es.upm.tfg.app.datos;

/**
 * Dónde se guarda la sesión entre aperturas de la app. En el móvil es {@link AlmacenSesion}, que
 * cifra el token de refresco con el Android Keystore; en las pruebas, una implementación en memoria.
 */
public interface AlmacenTokens {

    /** Token de refresco guardado, o null si no hay sesión. */
    String tokenRefresco();

    /** Sesión guardada (sin tokens), o null. */
    SesionGuardada sesion();

    void guardar(Dto.Sesion sesion);

    void borrar();

    /** Lo que la app necesita saber de la sesión sin llamar a la API. */
    final class SesionGuardada {
        public final long familiaId;
        public final long miembroId;
        public final String rol;
        public final String nombre;

        public SesionGuardada(long familiaId, long miembroId, String rol, String nombre) {
            this.familiaId = familiaId;
            this.miembroId = miembroId;
            this.rol = rol;
            this.nombre = nombre;
        }

        public boolean esAdulto() {
            return !"HIJO".equals(rol);
        }
    }
}
