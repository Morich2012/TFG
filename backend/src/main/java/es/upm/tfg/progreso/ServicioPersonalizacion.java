package es.upm.tfg.progreso;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.MiembroDto.Apariencia;
import es.upm.tfg.seguridad.UsuarioActual;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Personalización (RF-42). Colores, marcos, títulos y emblemas que se ganan al subir de nivel o con
 * un logro. Es una recompensa que no es dinero: premia aprender sin dar más monedas. Lo ve el propio
 * miembro y los adultos de su familia, que también pueden equipárselo (un niño pequeño puede pedir ayuda).
 */
@Service
public class ServicioPersonalizacion {

    private static final List<String> TIPOS = List.of("COLOR", "MARCO", "TITULO", "EMBLEMA");

    private final JdbcClient jdbc;
    private final ServicioMecanicas mecanicas;

    public ServicioPersonalizacion(JdbcClient jdbc, ServicioMecanicas mecanicas) {
        this.jdbc = jdbc;
        this.mecanicas = mecanicas;
    }

    @Transactional(readOnly = true)
    public List<AdornoDto> listar(UsuarioActual u, long miembroId) {
        Miembro m = mecanicas.visible(u, miembroId);
        Apariencia puesta = apariencia(miembroId);
        List<String> equipados = java.util.Arrays.asList(puesta.color(), puesta.marco(), puesta.titulo(),
                puesta.emblema());
        return jdbc.sql("""
                SELECT a.codigo, a.tipo, a.nombre, a.nivel_minimo, l.nombre AS logro,
                       (a.nivel_minimo IS NOT NULL AND a.nivel_minimo <= :nivel
                        OR lm.miembro_id IS NOT NULL) AS desbloqueado
                FROM adorno a
                LEFT JOIN logro l ON l.codigo = a.logro_codigo
                LEFT JOIN logro_miembro lm ON lm.logro_codigo = a.logro_codigo AND lm.miembro_id = :miembro
                ORDER BY CASE a.tipo WHEN 'COLOR' THEN 1 WHEN 'MARCO' THEN 2 WHEN 'TITULO' THEN 3 ELSE 4 END,
                         a.orden""")
                .param("nivel", nivel(m))
                .param("miembro", miembroId)
                .query((rs, i) -> new AdornoDto(rs.getString("codigo"), rs.getString("tipo"), rs.getString("nombre"),
                        (Integer) rs.getObject("nivel_minimo"), rs.getString("logro"),
                        rs.getBoolean("desbloqueado"), equipados.contains(rs.getString("codigo"))))
                .list();
    }

    /**
     * Cambia todo lo equipado de una vez: cada campo es el código de un adorno de ese tipo ya
     * desbloqueado, o null para no llevar ninguno.
     */
    @Transactional
    public Apariencia cambiar(UsuarioActual u, long miembroId, Apariencia nueva) {
        mecanicas.visible(u, miembroId);
        Map<String, AdornoDto> adornos = new java.util.HashMap<>();
        for (AdornoDto a : listar(u, miembroId)) {
            adornos.put(a.codigo(), a);
        }
        List<String> pedidos = java.util.Arrays.asList(nueva.color(), nueva.marco(), nueva.titulo(), nueva.emblema());
        for (int i = 0; i < TIPOS.size(); i++) {
            String codigo = pedidos.get(i);
            if (codigo == null) {
                continue;
            }
            AdornoDto a = adornos.get(codigo);
            if (a == null || !Objects.equals(a.tipo(), TIPOS.get(i))) {
                throw ErrorApi.datosInvalidos(TIPOS.get(i).toLowerCase() + ": no es un adorno de ese tipo");
            }
            if (!a.desbloqueado()) {
                throw ErrorApi.estadoInvalido(a.nivelMinimo() != null
                        ? "Todavía no lo tienes: se gana al llegar al nivel " + a.nivelMinimo()
                        : "Todavía no lo tienes: se gana con el logro «" + a.logro() + "»");
            }
        }
        jdbc.sql("UPDATE miembro SET color = ?, marco = ?, titulo = ?, emblema = ? WHERE id = ?")
                .params(nueva.color(), nueva.marco(), nueva.titulo(), nueva.emblema(), miembroId)
                .update();
        return nueva;
    }

    private Apariencia apariencia(long miembroId) {
        return jdbc.sql("SELECT color, marco, titulo, emblema FROM miembro WHERE id = ?")
                .param(miembroId)
                .query((rs, i) -> new Apariencia(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)))
                .single();
    }

    /** El nivel del libro de experiencia (la columna la mantiene el disparador). */
    private int nivel(Miembro m) {
        return jdbc.sql("SELECT nivel FROM miembro WHERE id = ?").param(m.getId()).query(Integer.class).single();
    }
}
