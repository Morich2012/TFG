package es.upm.tfg.tienda;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.CategoriaDto;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Catálogo de la tienda familiar (RF-14): los adultos publican recompensas con precio en monedas o
 * en euros (RF-35), partiendo o no de una plantilla (RF-37). Cada precio que tiene una recompensa
 * queda en {@code precio_recompensa}, para ver cómo cambia (la inflación de la iteración 4 lo usará).
 */
@Service
@Transactional
public class ServicioRecompensas {

    private static final String ICONO_POR_DEFECTO = "recompensa";

    private final TipoDeCambio cambio;
    private final JdbcClient jdbc;
    private final ServicioMecanicas mecanicas;

    public ServicioRecompensas(TipoDeCambio cambio, JdbcClient jdbc, ServicioMecanicas mecanicas) {
        this.mecanicas = mecanicas;
        this.cambio = cambio;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<PlantillaRecompensaDto> plantillas() {
        return jdbc.sql("""
                SELECT id, nombre, tipo, categoria_id, precio_sugerido, precio_euros, icono
                FROM plantilla_recompensa WHERE familia_id IS NULL ORDER BY precio_sugerido, id""")
                .query((rs, i) -> new PlantillaRecompensaDto(rs.getLong("id"), rs.getString("nombre"),
                        TipoRecompensa.valueOf(rs.getString("tipo")), rs.getLong("categoria_id"),
                        rs.getLong("precio_sugerido"), rs.getBigDecimal("precio_euros"), rs.getString("icono"), false))
                .list();
    }

    /**
     * Las recompensas a la venta, de la más barata a la más cara. Un hijo con la mecánica
     * OFERTA_DEMANDA las ve con el recargo de escasez ({@link Escasez}).
     */
    @Transactional(readOnly = true)
    public List<RecompensaDto> listar(UsuarioActual u) {
        List<RecompensaDto> lista = jdbc.sql(SELECT_RECOMPENSA
                        + " WHERE r.familia_id = ? AND r.archivada_en IS NULL ORDER BY r.precio, r.nombre")
                .param(u.familiaId()).query(ServicioRecompensas::dto).list();
        if (conEscasez(u)) {
            lista = lista.stream().map(RecompensaDto::conEscasez).toList();
        }
        return conPacks(u) ? lista : lista.stream().map(RecompensaDto::sinPack).toList();
    }

    /** Los adultos y los hijos con la mecánica COMPARAR_PRECIOS ven y compran los packs. */
    boolean conPacks(UsuarioActual u) {
        return u.esAdulto() || mecanicas.activa(u.miembroId(), "COMPARAR_PRECIOS");
    }

    /** Si al hijo del token se le aplica el precio por escasez. */
    boolean conEscasez(UsuarioActual u) {
        return !u.esAdulto() && mecanicas.activa(u.miembroId(), "OFERTA_DEMANDA");
    }

    public RecompensaDto crear(UsuarioActual u, RecompensaPeticion p) {
        int mpe = cambio.monedasPorEuro(u.familiaId());
        long precio = p.precio() != null ? p.precio() : TipoDeCambio.aMonedas(p.precioEuros(), mpe);
        comprobarCategoria(u, p.categoriaId());
        comprobarDineroReal(p.tipo(), precio, mpe);
        String icono = p.icono() != null ? p.icono() : iconoDePlantilla(u.familiaId(), p.plantillaId());
        comprobarPack(Boolean.TRUE.equals(p.suscripcion()), p.packUnidades(), p.packPrecio(), p.tipo(), mpe);
        long id = jdbc.sql("""
                INSERT INTO recompensa (familia_id, nombre, descripcion, tipo, categoria_id, precio, existencias,
                                        icono, creada_por, suscripcion, pack_unidades, pack_precio)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), p.nombre().strip(), vacioANull(p.descripcion()), p.tipo().name(),
                        p.categoriaId(), precio, p.existencias(), icono, u.miembroId(),
                        Boolean.TRUE.equals(p.suscripcion()), p.packUnidades(), p.packPrecio())
                .query(Long.class).single();
        guardarPrecio(id, precio, "ALTA");
        return obtener(u.familiaId(), id);
    }

    public RecompensaDto editar(UsuarioActual u, long recompensaId, RecompensaCambios c) {
        if (c.vacio()) {
            throw ErrorApi.datosInvalidos("No hay ningún cambio");
        }
        RecompensaDto actual = obtener(u.familiaId(), recompensaId);
        if (actual.archivada()) {
            throw ErrorApi.estadoInvalido("La recompensa ya no está en la tienda");
        }
        int mpe = cambio.monedasPorEuro(u.familiaId());
        Long precio = c.precio() != null ? c.precio()
                : c.precioEuros() != null ? Long.valueOf(TipoDeCambio.aMonedas(c.precioEuros(), mpe)) : null;
        if (c.categoriaId() != null) {
            comprobarCategoria(u, c.categoriaId());
        }
        comprobarDineroReal(c.tipo() != null ? c.tipo() : actual.tipo(), precio != null ? precio : actual.precio(), mpe);
        boolean suscripcion = c.suscripcion() != null ? c.suscripcion() : actual.suscripcion();
        Integer packUnidades = c.packUnidades() != null ? c.packUnidades() : actual.packUnidades();
        Long packPrecio = c.packPrecio() != null ? c.packPrecio() : actual.packPrecio();
        comprobarPack(suscripcion, packUnidades, packPrecio, c.tipo() != null ? c.tipo() : actual.tipo(), mpe);
        jdbc.sql("""
                UPDATE recompensa SET nombre = COALESCE(:nombre, nombre),
                       descripcion = COALESCE(:descripcion, descripcion), tipo = COALESCE(:tipo, tipo),
                       categoria_id = COALESCE(:categoria, categoria_id), precio = COALESCE(:precio, precio),
                       precio_exacto = CASE WHEN CAST(:precio AS BIGINT) IS NULL THEN precio_exacto END,
                       existencias = COALESCE(:existencias, existencias), icono = COALESCE(:icono, icono),
                       suscripcion = COALESCE(:suscripcion, suscripcion),
                       pack_unidades = COALESCE(:packUnidades, pack_unidades), pack_precio = COALESCE(:packPrecio, pack_precio)
                 WHERE id = :id AND familia_id = :familia""")
                .param("nombre", c.nombre() == null ? null : c.nombre().strip())
                .param("descripcion", c.descripcion())
                .param("tipo", c.tipo() == null ? null : c.tipo().name())
                .param("categoria", c.categoriaId())
                .param("precio", precio)
                .param("existencias", c.existencias())
                .param("icono", c.icono())
                .param("suscripcion", c.suscripcion())
                .param("packUnidades", c.packUnidades())
                .param("packPrecio", c.packPrecio())
                .param("id", recompensaId).param("familia", u.familiaId())
                .update();
        if (precio != null && precio != actual.precio()) {
            guardarPrecio(recompensaId, precio, "EDICION");
        }
        return obtener(u.familiaId(), recompensaId);
    }

    /** La retira de la tienda. No se borra: las compras ya hechas siguen apuntando a ella. */
    public void archivar(UsuarioActual u, long recompensaId) {
        int filas = jdbc.sql("""
                UPDATE recompensa SET archivada_en = COALESCE(archivada_en, now())
                 WHERE id = ? AND familia_id = ?""")
                .params(recompensaId, u.familiaId()).update();
        if (filas == 0) {
            throw ErrorApi.noEncontrado();
        }
        // Lo que ya no está en la tienda deja de cobrarse.
        jdbc.sql("UPDATE suscripcion SET estado = 'CANCELADA', cancelada_en = now() WHERE recompensa_id = ? AND estado <> 'CANCELADA'")
                .param(recompensaId).update();
    }

    @Transactional(readOnly = true)
    public List<PrecioHistoricoDto> precios(UsuarioActual u, long recompensaId) {
        obtener(u.familiaId(), recompensaId);
        return jdbc.sql("SELECT desde, precio, motivo FROM precio_recompensa WHERE recompensa_id = ? ORDER BY desde")
                .param(recompensaId)
                .query((rs, i) -> new PrecioHistoricoDto(rs.getObject("desde", OffsetDateTime.class),
                        rs.getLong("precio"), rs.getString("motivo")))
                .list();
    }

    RecompensaDto obtener(long familiaId, long recompensaId) {
        return jdbc.sql(SELECT_RECOMPENSA + " WHERE r.familia_id = ? AND r.id = ?")
                .params(familiaId, recompensaId).query(ServicioRecompensas::dto).optional()
                .orElseThrow(ErrorApi::noEncontrado);
    }

    /**
     * Si en la misma transacción se cambia dos veces el precio, now() es el mismo y chocaría con
     * la clave (recompensa_id, desde): se queda el último.
     */
    private void guardarPrecio(long recompensaId, long precio, String motivo) {
        jdbc.sql("""
                INSERT INTO precio_recompensa (recompensa_id, precio, motivo) VALUES (?, ?, ?)
                ON CONFLICT (recompensa_id, desde) DO UPDATE SET precio = EXCLUDED.precio, motivo = EXCLUDED.motivo""")
                .params(recompensaId, precio, motivo).update();
    }

    private void comprobarCategoria(UsuarioActual u, long categoriaId) {
        boolean existe = jdbc.sql("SELECT count(*) FROM categoria WHERE id = ? AND (familia_id IS NULL OR familia_id = ?)")
                .params(categoriaId, u.familiaId()).query(Long.class).single() > 0;
        if (!existe) {
            throw ErrorApi.datosInvalidos("La categoría no existe");
        }
    }

    /** Un pack no tiene sentido en una suscripción, y en dinero real también da céntimos exactos. */
    private static void comprobarPack(boolean suscripcion, Integer unidades, Long precio, TipoRecompensa tipo, int mpe) {
        if (unidades == null) {
            return;
        }
        if (suscripcion) {
            throw ErrorApi.datosInvalidos("Una suscripción no puede venderse en packs");
        }
        comprobarDineroReal(tipo, precio, mpe);
    }

    /** Una recompensa en dinero real tiene que poder pagarse en céntimos exactos. */
    private static void comprobarDineroReal(TipoRecompensa tipo, long precio, int mpe) {
        if (tipo == TipoRecompensa.DINERO_REAL && !TipoDeCambio.centimosExactos(precio, mpe)) {
            throw ErrorApi.datosInvalidos("Con " + mpe + " bellotas por euro, " + precio
                    + " bellotas no son céntimos exactos; prueba con " + TipoDeCambio.cantidadValidaCercana(precio, mpe));
        }
    }

    /** La plantilla puede ser del catálogo o de la propia familia, nunca de otra. */
    private String iconoDePlantilla(long familiaId, Long plantillaId) {
        if (plantillaId == null) {
            return ICONO_POR_DEFECTO;
        }
        return jdbc.sql("SELECT icono FROM plantilla_recompensa WHERE id = ? AND (familia_id IS NULL OR familia_id = ?)")
                .params(plantillaId, familiaId)
                .query(String.class).optional()
                .orElseThrow(() -> ErrorApi.datosInvalidos("La plantilla no existe"));
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static final String SELECT_RECOMPENSA = """
            SELECT r.id, r.nombre, r.descripcion, r.tipo, r.precio, r.existencias, r.icono, r.archivada_en, r.suscripcion,
                   r.pack_unidades, r.pack_precio,
                   c.id AS cat_id, c.nombre AS cat_nombre, c.icono AS cat_icono, f.monedas_por_euro
              FROM recompensa r
              JOIN categoria c ON c.id = r.categoria_id
              JOIN familia f ON f.id = r.familia_id
            """;

    private static RecompensaDto dto(ResultSet rs, int fila) throws SQLException {
        long precio = rs.getLong("precio");
        return new RecompensaDto(rs.getLong("id"), rs.getString("nombre"), rs.getString("descripcion"),
                TipoRecompensa.valueOf(rs.getString("tipo")),
                new CategoriaDto(rs.getLong("cat_id"), rs.getString("cat_nombre"), rs.getString("cat_icono")),
                precio, TipoDeCambio.aEuros(precio, rs.getInt("monedas_por_euro")),
                (Integer) rs.getObject("existencias"), rs.getString("icono"), rs.getObject("archivada_en") != null,
                rs.getBoolean("suscripcion"), precio, false, (Integer) rs.getObject("pack_unidades"),
                (Long) rs.getObject("pack_precio"));
    }
}
