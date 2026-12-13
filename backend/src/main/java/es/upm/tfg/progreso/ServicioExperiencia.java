package es.upm.tfg.progreso;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Único punto que da experiencia y logros (RF-22, RF-23), como {@code ServicioLibro} con el dinero.
 * Cada punto queda en {@code evento_experiencia} con su motivo y su origen, y la clave única por
 * origen impide darlo dos veces aunque el evento se repita. La base de datos suma la experiencia
 * (disparador) y aquí se recalcula el nivel con {@link CurvaNiveles}.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ServicioExperiencia {

    /** Prefijo del motivo de la experiencia que da un logro: {@code LOGRO_PRIMERA_META}. */
    static final String LOGRO = "LOGRO_";

    private final JdbcClient jdbc;

    public ServicioExperiencia(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Da {@code puntos} a un miembro si no se le dieron ya por el mismo motivo y origen.
     *
     * @return si se han dado ahora
     */
    public boolean ganar(long familiaId, long miembroId, String motivo, int puntos, String origenTipo, Long origenId) {
        if (puntos <= 0) {
            return false;
        }
        int filas = jdbc.sql("""
                INSERT INTO evento_experiencia (familia_id, miembro_id, puntos, motivo, origen_tipo, origen_id)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT ON CONSTRAINT evento_experiencia_uq DO NOTHING""")
                .params(familiaId, miembroId, puntos, motivo, origenTipo, origenId)
                .update();
        if (filas == 0) {
            return false;
        }
        int experiencia = jdbc.sql("SELECT experiencia FROM miembro WHERE id = ?").param(miembroId)
                .query(Integer.class).single();
        // El nivel solo sube: la experiencia no se puede quitar (libro de solo inserción).
        jdbc.sql("UPDATE miembro SET nivel = GREATEST(nivel, ?) WHERE id = ?")
                .params(CurvaNiveles.nivelDe(experiencia), miembroId)
                .update();
        return true;
    }

    /**
     * Concede un logro si aún no lo tenía, con la experiencia que vale.
     *
     * @return si lo ha conseguido ahora
     */
    public boolean conceder(long familiaId, long miembroId, String logro) {
        int filas = jdbc.sql("""
                INSERT INTO logro_miembro (miembro_id, logro_codigo) VALUES (?, ?)
                ON CONFLICT DO NOTHING""")
                .params(miembroId, logro)
                .update();
        if (filas == 0) {
            return false;
        }
        int puntos = jdbc.sql("SELECT puntos FROM logro WHERE codigo = ?").param(logro).query(Integer.class).single();
        ganar(familiaId, miembroId, LOGRO + logro, puntos, null, null);
        return true;
    }
}
