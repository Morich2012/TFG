package es.upm.tfg.app.datos;

/**
 * Objetos que viajan por la API, con los nombres de campo del contrato
 * (docs/diseno/api/openapi.yaml). Son clases con campos públicos porque Gson las rellena por
 * reflexión; los campos que el servidor no envía quedan a null.
 */
public final class Dto {

    private Dto() {
    }

    /** Esquema Sesion: respuesta de POST /sesiones. */
    public static class Sesion {
        public String tokenAcceso;
        public String tokenRefresco;
        public String expiraEn;
        public long familiaId;
        public Miembro miembro;
    }

    /** Esquema Miembro. rol: ADULTO_ADMIN, ADULTO o HIJO. */
    public static class Miembro {
        public long id;
        public String rol;
        public String nombre;
        public String avatar;

        public boolean esAdulto() {
            return !"HIJO".equals(rol);
        }
    }

    /** Esquema CodigoAcceso: respuesta al generar un código de vinculación. */
    public static class CodigoAcceso {
        public String codigo;
        public String expiraEn;
    }

    /** Esquema Cuenta. tipo: BANCO, MONEDERO o HUCHA. */
    public static class Cuenta {
        public long id;
        public String tipo;
        public String nombre;
        public long saldo;
        public Long titularId;
    }

    /** Esquema Asignacion. estado: PENDIENTE, HECHA, APROBADA, RECHAZADA o CADUCADA. */
    public static class Asignacion {
        public long id;
        public long tareaId;
        public long hijoId;
        public String fecha;
        public String estado;
        public String titulo;
        public String icono;
        public long recompensa;
        public String hechaEn;
        public Long movimientoId;
        public String comentario;
    }

    /** Cuerpo de POST /sesiones. Cada tipo usa unos campos; Gson no envía los que quedan a null. */
    public static class PeticionSesion {
        public final String tipo;
        public String email;
        public String contrasena;
        public String tokenRefresco;
        public String codigo;
        public String nombreDispositivo;

        private PeticionSesion(String tipo) {
            this.tipo = tipo;
        }

        public static PeticionSesion conContrasena(String email, String contrasena, String dispositivo) {
            PeticionSesion p = new PeticionSesion("CONTRASENA");
            p.email = email;
            p.contrasena = contrasena;
            p.nombreDispositivo = dispositivo;
            return p;
        }

        public static PeticionSesion conCodigoVinculacion(String codigo, String dispositivo) {
            PeticionSesion p = new PeticionSesion("CODIGO_VINCULACION");
            p.codigo = codigo;
            p.nombreDispositivo = dispositivo;
            return p;
        }

        public static PeticionSesion conTokenRefresco(String token) {
            PeticionSesion p = new PeticionSesion("TOKEN_REFRESCO");
            p.tokenRefresco = token;
            return p;
        }
    }

    /** Esquema RevisionPeticion. resultado: APROBADA o RECHAZADA (con comentario). */
    public static class Revision {
        public final String resultado;
        public final String comentario;

        public Revision(String resultado, String comentario) {
            this.resultado = resultado;
            this.comentario = comentario;
        }
    }

    /** Esquema Problema (RFC 9457): los errores de la API. */
    public static class Problema {
        public String codigo;
        public String title;
        public String detail;
        public int status;
    }
}
