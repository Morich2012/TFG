package es.upm.tfg.tienda;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Lista de deseos con espera (mecánica LISTA_DESEOS). Apuntar algo bloquea su compra durante los
 * días de espera de la familia; pasados, el hijo decide si lo compra o lo quita. Lo que enseña es
 * que muchas ganas de comprar se pasan solas (compra impulsiva), sin prohibir nada: lo que no está
 * en la lista se sigue pudiendo comprar.
 */
@Service
@Transactional
public class ServicioDeseos {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'a las' H:mm",
            Locale.forLanguageTag("es-ES"));

    private final JdbcClient jdbc;
    private final Clock reloj;
    private final CalendarioFamilia calendario;
    private final ApplicationEventPublisher eventos;

    public ServicioDeseos(JdbcClient jdbc, Clock reloj, CalendarioFamilia calendario,
            ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.reloj = reloj;
        this.calendario = calendario;
        this.eventos = eventos;
    }

    /** El hijo apunta una recompensa; podrá comprarla dentro de los días de espera de la familia. */
    public DeseoDto apuntar(UsuarioActual u, long recompensaId) {
        Map<String, Object> r = jdbc.sql("SELECT precio, archivada_en FROM recompensa WHERE id = ? AND familia_id = ?")
                .params(recompensaId, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (r.get("archivada_en") != null) {
            throw ErrorApi.estadoInvalido("Eso ya no está en la tienda");
        }
        boolean yaEsta = jdbc.sql("SELECT count(*) FROM deseo WHERE hijo_id = ? AND recompensa_id = ? AND estado = 'ESPERANDO'")
                .params(u.miembroId(), recompensaId).query(Long.class).single() > 0;
        if (yaEsta) {
            throw ErrorApi.estadoInvalido("Ya está en tu lista de deseos");
        }
        int dias = jdbc.sql("SELECT dias_espera_deseos FROM familia WHERE id = ?").param(u.familiaId())
                .query(Integer.class).single();
        Instant ahora = reloj.instant();
        long id = jdbc.sql("""
                INSERT INTO deseo (familia_id, hijo_id, recompensa_id, precio_apuntado, creado_en, disponible_en)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), recompensaId, ((Number) r.get("precio")).longValue(),
                        Timestamp.from(ahora), Timestamp.from(ahora.plus(Duration.ofDays(dias))))
                .query(Long.class).single();
        return obtener(u.familiaId(), id);
    }

    /** Un adulto ve los de todos (o los de un hijo); un hijo, solo los suyos. */
    @Transactional(readOnly = true)
    public List<DeseoDto> listar(UsuarioActual u, String estado, Long hijoId) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE d.familia_id = :familia AND d.estado = :estado");
        Map<String, Object> p = new HashMap<>();
        p.put("familia", u.familiaId());
        p.put("estado", estado);
        Long hijo = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        if (hijo != null) {
            sql.append(" AND d.hijo_id = :hijo");
            p.put("hijo", hijo);
        }
        sql.append(" ORDER BY d.disponible_en, d.id");
        return jdbc.sql(sql.toString()).params(p).query(this::dto).list();
    }

    /**
     * Lo quita de la lista. Si ya había pasado la espera, es que se lo ha pensado y ya no lo quiere:
     * eso es lo que se premia. Quitarlo antes no tiene premio (bastaría con apuntar y quitar).
     */
    public void descartar(UsuarioActual u, long deseoId) {
        Map<String, Object> d = jdbc.sql("""
                SELECT estado, disponible_en FROM deseo WHERE id = ? AND familia_id = ? AND hijo_id = ? FOR UPDATE""")
                .params(deseoId, u.familiaId(), u.miembroId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (!"ESPERANDO".equals(d.get("estado"))) {
            throw ErrorApi.estadoInvalido("Ya no está en tu lista");
        }
        Instant ahora = reloj.instant();
        jdbc.sql("UPDATE deseo SET estado = 'DESCARTADO', resuelto_en = ? WHERE id = ?")
                .params(Timestamp.from(ahora), deseoId).update();
        if (!((Timestamp) d.get("disponible_en")).toInstant().isAfter(ahora)) {
            eventos.publishEvent(new DeseoPensado(u.familiaId(), u.miembroId(), deseoId));
        }
    }

    /**
     * Antes de cobrar una compra: si la recompensa está en la lista del hijo esperando, responde 409
     * hasta que pase la espera; si ya ha pasado, devuelve el deseo para marcarlo comprado.
     */
    Optional<Long> comprobarAntesDeComprar(UsuarioActual u, long recompensaId) {
        if (u.esAdulto()) {
            return Optional.empty();
        }
        return jdbc.sql("""
                SELECT id, disponible_en FROM deseo WHERE hijo_id = ? AND recompensa_id = ? AND estado = 'ESPERANDO'
                   FOR UPDATE""")
                .params(u.miembroId(), recompensaId).query().listOfRows().stream().findFirst().map(d -> {
                    Instant disponible = ((Timestamp) d.get("disponible_en")).toInstant();
                    if (disponible.isAfter(reloj.instant())) {
                        ZoneId zona = calendario.zona(u.familiaId());
                        throw ErrorApi.estadoInvalido("Está en tu lista de deseos: podrás comprarlo el "
                                + FECHA.format(disponible.atZone(zona)));
                    }
                    return ((Number) d.get("id")).longValue();
                });
    }

    void marcarComprado(long deseoId, long compraId) {
        jdbc.sql("UPDATE deseo SET estado = 'COMPRADO', compra_id = ?, resuelto_en = ? WHERE id = ?")
                .params(compraId, Timestamp.from(reloj.instant()), deseoId).update();
    }

    private DeseoDto obtener(long familiaId, long id) {
        return jdbc.sql(SELECT + " WHERE d.familia_id = ? AND d.id = ?").params(familiaId, id).query(this::dto)
                .optional().orElseThrow(ErrorApi::noEncontrado);
    }

    private static final String SELECT = """
            SELECT d.id, d.hijo_id, d.recompensa_id, r.nombre, d.precio_apuntado, r.precio, d.creado_en,
                   d.disponible_en, d.estado, d.compra_id
              FROM deseo d JOIN recompensa r ON r.id = d.recompensa_id
            """;

    private DeseoDto dto(ResultSet rs, int fila) throws SQLException {
        OffsetDateTime disponible = rs.getObject("disponible_en", OffsetDateTime.class);
        return new DeseoDto(rs.getLong("id"), rs.getLong("hijo_id"), rs.getLong("recompensa_id"), rs.getString("nombre"),
                rs.getLong("precio_apuntado"), rs.getLong("precio"), rs.getObject("creado_en", OffsetDateTime.class),
                disponible, !disponible.toInstant().isAfter(reloj.instant()), rs.getString("estado"),
                (Long) rs.getObject("compra_id"));
    }
}
