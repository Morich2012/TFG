package es.upm.tfg.plantillas;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.seguridad.UsuarioActual;
import es.upm.tfg.tareas.PlantillaTareaDto;
import es.upm.tfg.tienda.PlantillaRecompensaDto;
import es.upm.tfg.tienda.TipoDeCambio;
import es.upm.tfg.tienda.TipoRecompensa;

/**
 * «Mis plantillas» (RF-37, V28): las tareas y premios ya hechos que ve cada familia al crear uno.
 * Son las del catálogo, con el nombre y el precio que la familia les haya cambiado y sin las que
 * haya quitado ({@code plantilla_ajuste}), más las que ha añadido ella ({@code familia_id}). Cambiar
 * o quitar una del catálogo solo afecta a esa familia.
 */
@Service
public class ServicioPlantillas {

    static final String TAREA = "TAREA";
    static final String RECOMPENSA = "RECOMPENSA";
    /** Grupo de las tareas que añade la familia, si no dice otro. */
    static final String GRUPO_PROPIAS = "mias";

    private final JdbcClient jdbc;
    private final TipoDeCambio cambio;

    public ServicioPlantillas(JdbcClient jdbc, TipoDeCambio cambio) {
        this.jdbc = jdbc;
        this.cambio = cambio;
    }

    /** Cuerpo de crearPlantillaTarea. */
    public record NuevaPlantillaTarea(String titulo, String grupo, long recompensaSugerida, String icono) {
    }

    /** Cuerpo de crearPlantillaRecompensa. {@code precioEuros} solo en las de dinero real. */
    public record NuevaPlantillaRecompensa(String nombre, TipoRecompensa tipo, long categoriaId, Long precioSugerido,
            BigDecimal precioEuros, String icono) {
    }

    /** Cuerpo de editarPlantilla*: solo cambia lo que viene. */
    public record CambiosPlantilla(String nombre, Long precio, BigDecimal precioEuros) {
    }

    // ---------------------------------------------------------------- Tareas

    @Transactional(readOnly = true)
    public List<PlantillaTareaDto> tareas(UsuarioActual u) {
        return jdbc.sql("""
                SELECT p.id, coalesce(a.nombre, p.titulo) AS titulo, p.grupo, p.icono,
                       coalesce(a.precio, p.recompensa_sugerida) AS recompensa, p.familia_id IS NOT NULL AS propia
                  FROM plantilla_tarea p
                  LEFT JOIN plantilla_ajuste a ON a.familia_id = :familia AND a.tipo = 'TAREA' AND a.plantilla_id = p.id
                 WHERE (p.familia_id IS NULL OR p.familia_id = :familia) AND NOT coalesce(a.oculta, FALSE)
                 ORDER BY p.familia_id NULLS FIRST, p.grupo, p.id""")
                .param("familia", u.familiaId())
                .query((rs, i) -> new PlantillaTareaDto(rs.getLong("id"), rs.getString("titulo"), rs.getString("grupo"),
                        rs.getString("icono"), rs.getLong("recompensa"), rs.getBoolean("propia")))
                .list();
    }

    @Transactional
    public PlantillaTareaDto crearTarea(UsuarioActual u, NuevaPlantillaTarea p) {
        long id = jdbc.sql("""
                INSERT INTO plantilla_tarea (familia_id, titulo, grupo, recompensa_sugerida, icono)
                VALUES (?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), p.titulo().strip(), p.grupo() == null ? GRUPO_PROPIAS : p.grupo(),
                        p.recompensaSugerida(), p.icono() == null ? "tarea" : p.icono())
                .query(Long.class).single();
        return tarea(u, id);
    }

    /** La propia se cambia sin más; la del catálogo, solo para esta familia. */
    @Transactional
    public PlantillaTareaDto editarTarea(UsuarioActual u, long id, CambiosPlantilla c) {
        if (c.precioEuros() != null) {
            throw ErrorApi.datosInvalidos("Las tareas no tienen precio en euros");
        }
        if (propia(TAREA, u, id)) {
            jdbc.sql("""
                    UPDATE plantilla_tarea SET titulo = coalesce(?, titulo), recompensa_sugerida = coalesce(?, recompensa_sugerida)
                     WHERE id = ?""")
                    .params(c.nombre() == null ? null : c.nombre().strip(), c.precio(), id).update();
        } else {
            ajustar(u, TAREA, id, c, null);
        }
        return tarea(u, id);
    }

    @Transactional
    public void quitarTarea(UsuarioActual u, long id) {
        quitar(u, TAREA, id);
    }

    private PlantillaTareaDto tarea(UsuarioActual u, long id) {
        return tareas(u).stream().filter(p -> p.id() == id).findFirst().orElseThrow(ErrorApi::noEncontrado);
    }

    // ---------------------------------------------------------------- Premios

    @Transactional(readOnly = true)
    public List<PlantillaRecompensaDto> recompensas(UsuarioActual u) {
        return jdbc.sql("""
                SELECT p.id, coalesce(a.nombre, p.nombre) AS nombre, p.tipo, p.categoria_id,
                       coalesce(a.precio, p.precio_sugerido) AS precio, coalesce(a.precio_euros, p.precio_euros) AS euros,
                       p.icono, p.familia_id IS NOT NULL AS propia
                  FROM plantilla_recompensa p
                  LEFT JOIN plantilla_ajuste a ON a.familia_id = :familia AND a.tipo = 'RECOMPENSA' AND a.plantilla_id = p.id
                 WHERE (p.familia_id IS NULL OR p.familia_id = :familia) AND NOT coalesce(a.oculta, FALSE)
                 ORDER BY p.familia_id NULLS FIRST, precio, p.id""")
                .param("familia", u.familiaId())
                .query((rs, i) -> new PlantillaRecompensaDto(rs.getLong("id"), rs.getString("nombre"),
                        TipoRecompensa.valueOf(rs.getString("tipo")), rs.getLong("categoria_id"), rs.getLong("precio"),
                        rs.getBigDecimal("euros"), rs.getString("icono"), rs.getBoolean("propia")))
                .list();
    }

    /** Las de dinero real llevan su precio en euros, y las bellotas salen del cambio de la familia. */
    @Transactional
    public PlantillaRecompensaDto crearRecompensa(UsuarioActual u, NuevaPlantillaRecompensa p) {
        boolean dinero = p.tipo() == TipoRecompensa.DINERO_REAL;
        if (dinero != (p.precioEuros() != null)) {
            throw ErrorApi.datosInvalidos(dinero ? "Falta el precio en euros" : "Solo el dinero real tiene precio en euros");
        }
        long precio = dinero ? TipoDeCambio.aMonedas(p.precioEuros(), cambio.monedasPorEuro(u.familiaId()))
                : p.precioSugerido() == null ? 0 : p.precioSugerido();
        if (precio <= 0) {
            throw ErrorApi.datosInvalidos("Falta el precio");
        }
        boolean categoria = jdbc.sql("SELECT count(*) FROM categoria WHERE id = ? AND (familia_id IS NULL OR familia_id = ?)")
                .params(p.categoriaId(), u.familiaId()).query(Long.class).single() > 0;
        if (!categoria) {
            throw ErrorApi.datosInvalidos("La categoría no existe");
        }
        long id = jdbc.sql("""
                INSERT INTO plantilla_recompensa (familia_id, nombre, tipo, categoria_id, precio_sugerido, precio_euros, icono)
                VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), p.nombre().strip(), p.tipo().name(), p.categoriaId(), precio, p.precioEuros(),
                        p.icono() == null ? "recompensa" : p.icono())
                .query(Long.class).single();
        return recompensa(u, id);
    }

    @Transactional
    public PlantillaRecompensaDto editarRecompensa(UsuarioActual u, long id, CambiosPlantilla c) {
        PlantillaRecompensaDto actual = recompensa(u, id);
        boolean dinero = actual.tipo() == TipoRecompensa.DINERO_REAL;
        Long precio = c.precio();
        if (dinero && c.precio() != null) {
            throw ErrorApi.datosInvalidos("El dinero real se cambia en euros");
        }
        if (!dinero && c.precioEuros() != null) {
            throw ErrorApi.datosInvalidos("Solo el dinero real tiene precio en euros");
        }
        if (dinero && c.precioEuros() != null) {
            precio = TipoDeCambio.aMonedas(c.precioEuros(), cambio.monedasPorEuro(u.familiaId()));
        }
        if (propia(RECOMPENSA, u, id)) {
            jdbc.sql("""
                    UPDATE plantilla_recompensa SET nombre = coalesce(?, nombre), precio_sugerido = coalesce(?, precio_sugerido),
                           precio_euros = coalesce(?, precio_euros)
                     WHERE id = ?""")
                    .params(c.nombre() == null ? null : c.nombre().strip(), precio, c.precioEuros(), id).update();
        } else {
            ajustar(u, RECOMPENSA, id, new CambiosPlantilla(c.nombre(), precio, null), c.precioEuros());
        }
        return recompensa(u, id);
    }

    @Transactional
    public void quitarRecompensa(UsuarioActual u, long id) {
        quitar(u, RECOMPENSA, id);
    }

    private PlantillaRecompensaDto recompensa(UsuarioActual u, long id) {
        return recompensas(u).stream().filter(p -> p.id() == id).findFirst().orElseThrow(ErrorApi::noEncontrado);
    }

    // ---------------------------------------------------------------- Comunes

    /**
     * Si es de la familia ({@code true}) o del catálogo ({@code false}); 404 si no existe, es de otra
     * familia o ya la ha quitado.
     */
    private boolean propia(String tipo, UsuarioActual u, long id) {
        String tabla = TAREA.equals(tipo) ? "plantilla_tarea" : "plantilla_recompensa";
        Long familia = jdbc.sql("""
                SELECT coalesce(p.familia_id, 0) FROM %s p
                  LEFT JOIN plantilla_ajuste a ON a.familia_id = :familia AND a.tipo = :tipo AND a.plantilla_id = p.id
                 WHERE p.id = :id AND (p.familia_id IS NULL OR p.familia_id = :familia) AND NOT coalesce(a.oculta, FALSE)"""
                .formatted(tabla))
                .param("familia", u.familiaId()).param("tipo", tipo).param("id", id)
                .query(Long.class).optional().orElseThrow(ErrorApi::noEncontrado);
        return familia != 0;
    }

    /** Lo que esta familia le cambia a una del catálogo; lo que no viene se queda como estaba. */
    private void ajustar(UsuarioActual u, String tipo, long id, CambiosPlantilla c, BigDecimal euros) {
        jdbc.sql("""
                INSERT INTO plantilla_ajuste (familia_id, tipo, plantilla_id, nombre, precio, precio_euros)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (familia_id, tipo, plantilla_id) DO UPDATE
                   SET nombre = coalesce(EXCLUDED.nombre, plantilla_ajuste.nombre),
                       precio = coalesce(EXCLUDED.precio, plantilla_ajuste.precio),
                       precio_euros = coalesce(EXCLUDED.precio_euros, plantilla_ajuste.precio_euros)""")
                .params(u.familiaId(), tipo, id, c.nombre() == null ? null : c.nombre().strip(), c.precio(), euros)
                .update();
    }

    /** La propia se borra; la del catálogo deja de salirle a esta familia. */
    private void quitar(UsuarioActual u, String tipo, long id) {
        if (propia(tipo, u, id)) {
            jdbc.sql("DELETE FROM %s WHERE id = ? AND familia_id = ?"
                    .formatted(TAREA.equals(tipo) ? "plantilla_tarea" : "plantilla_recompensa"))
                    .params(id, u.familiaId()).update();
            return;
        }
        jdbc.sql("""
                INSERT INTO plantilla_ajuste (familia_id, tipo, plantilla_id, oculta) VALUES (?, ?, ?, TRUE)
                ON CONFLICT (familia_id, tipo, plantilla_id) DO UPDATE SET oculta = TRUE""")
                .params(u.familiaId(), tipo, id).update();
    }
}
