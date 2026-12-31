package es.upm.tfg.progreso;

import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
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

    /** Prefijo del motivo de la experiencia de una lección de Ardi: {@code LECCION_TIENDA}. */
    static final String LECCION = "LECCION_";

    private final JdbcClient jdbc;
    private final ServicioLibro libro;

    public ServicioExperiencia(JdbcClient jdbc, ServicioLibro libro) {
        this.jdbc = jdbc;
        this.libro = libro;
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
        pagarLogro(familiaId, miembroId, logro);
        return true;
    }

    /**
     * Si la familia lo ha activado, los padres premian el logro con bellotas desde su banco, como una
     * tarea: el premio sigue respaldado por dinero de verdad. Solo los hijos tienen monedero.
     */
    private void pagarLogro(long familiaId, long miembroId, String logro) {
        int bellotas = jdbc.sql("SELECT bellotas_por_logro FROM familia WHERE id = ?").param(familiaId)
                .query(Integer.class).single();
        if (bellotas <= 0) {
            return;
        }
        libro.monedero(familiaId, miembroId).ifPresent(monedero -> {
            String nombre = jdbc.sql("SELECT nombre FROM logro WHERE codigo = ?").param(logro)
                    .query(String.class).single();
            libro.registrar(NuevoMovimiento.de(familiaId, libro.banco(familiaId), monedero, bellotas,
                    TipoMovimiento.RECOMPENSA_LOGRO, recortar("Logro: " + nombre), null));
        });
    }

    private static String recortar(String texto) {
        return texto.length() <= 120 ? texto : texto.substring(0, 119) + "…";
    }
}
