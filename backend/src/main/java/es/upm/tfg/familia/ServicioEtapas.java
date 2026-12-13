package es.upm.tfg.familia;

import java.time.Clock;
import java.time.Year;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Calcula la etapa de un hijo (RF-34). Se abre una etapa cuando el hijo tiene la edad y el
 * nivel mínimos de la tabla {@code etapa}; los padres pueden fijarla a mano.
 *
 * <p>Como solo se guarda el año de nacimiento (RNF-05), la edad es la que cumple este año.
 */
@Service
public class ServicioEtapas {

    private final JdbcClient jdbc;
    private final Clock reloj;
    private volatile List<Etapa> etapas;

    public ServicioEtapas(JdbcClient jdbc, Clock reloj) {
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    /** Etapa del miembro, o {@code null} si es un adulto. */
    public Integer etapaDe(Miembro m) {
        if (m.getRol().esAdulto()) {
            return null;
        }
        if (m.getEtapaFijada() != null) {
            return m.getEtapaFijada().intValue();
        }
        Integer edad = edad(m);
        if (edad == null) {
            return 1;
        }
        int nivel = m.getNivel();
        return etapas().stream()
                .filter(e -> edad >= e.edadMinima() && nivel >= e.nivelMinimo())
                .mapToInt(Etapa::numero)
                .max()
                .orElse(1);
    }

    /** Edad que cumple el hijo este año, o {@code null} si no se sabe su año de nacimiento. */
    public Integer edad(Miembro m) {
        return m.getAnioNacimiento() == null ? null : Year.now(reloj).getValue() - m.getAnioNacimiento();
    }

    /** Datos de una etapa del catálogo (1 a 5). */
    public Etapa etapa(int numero) {
        return etapas().stream().filter(e -> e.numero() == numero).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No existe la etapa " + numero));
    }

    /** El catálogo lo carga la migración V1 y no cambia en ejecución, así que se lee una vez. */
    private List<Etapa> etapas() {
        List<Etapa> actual = etapas;
        if (actual == null) {
            actual = jdbc.sql("SELECT numero, nombre, edad_minima, nivel_minimo FROM etapa ORDER BY numero")
                    .query((rs, i) -> new Etapa(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getInt(4)))
                    .list();
            etapas = actual;
        }
        return actual;
    }

    public record Etapa(int numero, String nombre, int edadMinima, int nivelMinimo) {
    }
}
