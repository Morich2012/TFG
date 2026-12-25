package es.upm.tfg.tienda;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.progreso.ServicioExperiencia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * La comparación del día (mecánica COMPARAR_PRECIOS): dos ofertas del mismo producto y la
 * pregunta «¿cuál sale más barata por unidad?». La genera el servidor la primera vez que el hijo
 * la pide cada día, para que no se pueda repetir hasta acertar. A veces el pack grande es más caro
 * por unidad: así aprende a hacer la división en vez de suponer.
 */
@Service
@Transactional
public class ServicioComparaciones {

    static final int PUNTOS = 10;
    static final int ACIERTOS_LOGRO = 5;
    private static final List<String> PRODUCTOS = List.of("cromos", "chicles", "pegatinas", "canicas", "lápices",
            "gominolas", "sobres de cartas", "rotuladores");

    private final JdbcClient jdbc;
    private final CalendarioFamilia calendario;
    private final ServicioExperiencia experiencia;
    private final RandomGenerator azar;

    public ServicioComparaciones(JdbcClient jdbc, CalendarioFamilia calendario, ServicioExperiencia experiencia) {
        this.jdbc = jdbc;
        this.calendario = calendario;
        this.experiencia = experiencia;
        // SplittableRandom está en java.base: el JRE reducido de la imagen de producción no trae
        // el módulo jdk.random que necesita RandomGenerator.getDefault().
        this.azar = new SplittableRandom();
    }

    public ComparacionDto deHoy(UsuarioActual u) {
        LocalDate hoy = calendario.hoy(u.familiaId());
        var existente = jdbc.sql(SELECT + " WHERE hijo_id = ? AND dia = ?").params(u.miembroId(), hoy)
                .query(ServicioComparaciones::dto).optional();
        if (existente.isPresent()) {
            return existente.get();
        }
        long[] o = generar(azar);
        jdbc.sql("""
                INSERT INTO comparacion (familia_id, hijo_id, dia, producto, unidades_a, precio_a, unidades_b, precio_b)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (hijo_id, dia) DO NOTHING""")
                .params(u.familiaId(), u.miembroId(), hoy, PRODUCTOS.get(azar.nextInt(PRODUCTOS.size())),
                        o[0], o[1], o[2], o[3])
                .update();
        return jdbc.sql(SELECT + " WHERE hijo_id = ? AND dia = ?").params(u.miembroId(), hoy)
                .query(ServicioComparaciones::dto).single();
    }

    /**
     * Dos ofertas sin empate: una pequeña (1 a 3 unidades) y un pack (4 a 10). El pack sale más
     * barato por unidad dos de cada tres veces. Devuelve {unidadesA, precioA, unidadesB, precioB}.
     */
    static long[] generar(RandomGenerator azar) {
        while (true) {
            int ua = 1 + azar.nextInt(3);
            int ub = 4 + azar.nextInt(7);
            long unitario = 2 + azar.nextInt(6);
            long pa = ua * unitario;
            // Precio unitario del pack: con descuento (lo normal) o con recargo (la trampa).
            boolean packBarato = azar.nextInt(3) < 2;
            double factor = packBarato ? 0.6 + azar.nextDouble() * 0.3 : 1.1 + azar.nextDouble() * 0.3;
            long pb = Math.max(1, Math.round(ub * unitario * factor));
            if (pa * ub != pb * ua) {
                return azar.nextBoolean() ? new long[] {ua, pa, ub, pb} : new long[] {ub, pb, ua, pa};
            }
        }
    }

    public ComparacionDto responder(UsuarioActual u, long id, String respuesta) {
        Map<String, Object> c = jdbc.sql("""
                SELECT unidades_a, precio_a, unidades_b, precio_b, respuesta FROM comparacion
                 WHERE id = ? AND familia_id = ? AND hijo_id = ? FOR UPDATE""")
                .params(id, u.familiaId(), u.miembroId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        if (c.get("respuesta") != null) {
            throw ErrorApi.estadoInvalido("Ya has respondido la comparación de hoy: mañana habrá otra");
        }
        String correcta = correcta(n(c, "unidades_a"), n(c, "precio_a"), n(c, "unidades_b"), n(c, "precio_b"));
        boolean acertada = correcta.equals(respuesta);
        jdbc.sql("UPDATE comparacion SET respuesta = ?, acertada = ?, respondida_en = now() WHERE id = ?")
                .params(respuesta, acertada, id).update();
        if (acertada) {
            experiencia.ganar(u.familiaId(), u.miembroId(), "COMPARACION_ACERTADA", PUNTOS, "COMPARACION", id);
            long aciertos = jdbc.sql("SELECT count(*) FROM comparacion WHERE hijo_id = ? AND acertada")
                    .param(u.miembroId()).query(Long.class).single();
            if (aciertos >= ACIERTOS_LOGRO) {
                experiencia.conceder(u.familiaId(), u.miembroId(), "OJO_COMPRADOR");
            }
        }
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(ServicioComparaciones::dto).single();
    }

    /** La de menor precio por unidad: pa/ua < pb/ub ⇔ pa·ub < pb·ua (sin decimales). */
    static String correcta(long ua, long pa, long ub, long pb) {
        return pa * ub < pb * ua ? "A" : "B";
    }

    private static long n(Map<String, Object> fila, String columna) {
        return ((Number) fila.get(columna)).longValue();
    }

    private static final String SELECT = """
            SELECT id, dia, producto, unidades_a, precio_a, unidades_b, precio_b, respuesta, acertada FROM comparacion
            """;

    private static ComparacionDto dto(ResultSet rs, int fila) throws SQLException {
        int ua = rs.getInt("unidades_a");
        long pa = rs.getLong("precio_a");
        int ub = rs.getInt("unidades_b");
        long pb = rs.getLong("precio_b");
        String respuesta = rs.getString("respuesta");
        return new ComparacionDto(rs.getLong("id"), rs.getObject("dia", LocalDate.class), rs.getString("producto"),
                new ComparacionDto.Oferta(ua, pa), new ComparacionDto.Oferta(ub, pb), respuesta,
                (Boolean) rs.getObject("acertada"), respuesta == null ? null : correcta(ua, pa, ub, pb));
    }
}
