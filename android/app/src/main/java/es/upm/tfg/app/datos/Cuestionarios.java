package es.upm.tfg.app.datos;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Qué cuestionario de conocimientos le toca a un miembro (RF-44): el inicial si no lo ha hecho; el
 * final cuando ha pasado una semana desde el inicial (la misma espera que exige el servidor), y
 * ninguno si ya ha hecho los dos. Sin Android, para probarlo con JUnit.
 */
public final class Cuestionarios {

    public static final String HIJOS = "CONOCIMIENTOS_HIJOS";
    public static final String ADULTOS = "CONOCIMIENTOS_ADULTOS";
    public static final String INICIAL = "INICIAL";
    public static final String FINAL = "FINAL";
    /** ServicioCuestionarios.ESPERA_FINAL en el servidor. */
    public static final Duration ESPERA_FINAL = Duration.ofDays(7);

    private Cuestionarios() {
    }

    public static String codigo(boolean adulto) {
        return adulto ? ADULTOS : HIJOS;
    }

    /** El turno de un miembro: qué momento puede responder ahora y, si espera al final, desde cuándo. */
    public static final class Turno {
        /** INICIAL, FINAL o null si ahora no puede responder ninguno. */
        public final String momento;
        /** Cuándo podrá hacer el final, si está esperando; si no, null. */
        public final Instant finalDesde;
        public final Dto.IntentoResultado inicial;
        public final Dto.IntentoResultado fin;

        Turno(String momento, Instant finalDesde, Dto.IntentoResultado inicial, Dto.IntentoResultado fin) {
            this.momento = momento;
            this.finalDesde = finalDesde;
            this.inicial = inicial;
            this.fin = fin;
        }

        public boolean terminado() {
            return fin != null;
        }
    }

    /** {@code resultados} puede traer los de otros miembros y cuestionarios: solo cuentan los suyos. */
    public static Turno turno(List<Dto.IntentoResultado> resultados, long miembroId, String codigo, Instant ahora) {
        Dto.IntentoResultado inicial = buscar(resultados, miembroId, codigo, INICIAL);
        Dto.IntentoResultado fin = buscar(resultados, miembroId, codigo, FINAL);
        if (inicial == null) {
            return new Turno(INICIAL, null, null, null);
        }
        if (fin != null) {
            return new Turno(null, null, inicial, fin);
        }
        Instant desde = OffsetDateTime.parse(inicial.respondidoEn).toInstant().plus(ESPERA_FINAL);
        return ahora.isBefore(desde) ? new Turno(null, desde, inicial, null) : new Turno(FINAL, null, inicial, null);
    }

    public static Dto.IntentoResultado buscar(List<Dto.IntentoResultado> resultados, long miembroId, String codigo,
            String momento) {
        for (Dto.IntentoResultado r : resultados) {
            if (r.miembroId == miembroId && codigo.equals(r.cuestionario) && momento.equals(r.momento)) {
                return r;
            }
        }
        return null;
    }
}
