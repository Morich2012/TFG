package es.upm.tfg.cuestionarios;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.comun.RestriccionBd;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.Rol;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;
import java.sql.Array;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cuestionario de conocimientos antes y después (RF-44). Cada miembro responde el de su
 * destinatario (hijo o adulto) una vez al empezar y otra al final; la corrección se hace aquí y la
 * opción correcta no sale nunca del servidor.
 */
@Service
public class ServicioCuestionarios {

    /** Tiempo mínimo entre el cuestionario inicial y el final, para que haya algo que medir. */
    static final Duration ESPERA_FINAL = Duration.ofDays(7);
    static final String HABITO = "HABITO";

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final Clock reloj;

    public ServicioCuestionarios(JdbcClient jdbc, ServicioFamilia familia, Clock reloj) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.reloj = reloj;
    }

    /** {@code correcta} es null en las de hábito. */
    private record Pregunta(long id, String enunciado, String area, String tipo, List<String> opciones,
            Integer correcta) {

        boolean habito() {
            return HABITO.equals(tipo);
        }
    }

    private record Cuestionario(long id, String codigo, String titulo, String destinatario) {
    }

    @Transactional(readOnly = true)
    public CuestionarioDto obtener(String codigo) {
        Cuestionario c = cuestionario(codigo);
        return new CuestionarioDto(c.codigo(), c.titulo(), preguntas(c.id()).stream()
                .map(p -> new CuestionarioDto.Pregunta(p.id(), p.enunciado(), p.area(), p.tipo(), p.opciones()))
                .toList());
    }

    /**
     * Corrige y guarda las respuestas. Cada uno responde solo el suyo, y el cuestionario tiene que ser
     * el de su rol; hay que contestar todas las preguntas, una vez cada una. El final necesita el inicial
     * hecho hace al menos {@link #ESPERA_FINAL}. Las de conocimiento suman aciertos por área; las de
     * hábito, la posición de la opción elegida (de la peor, 0, a la mejor).
     */
    @Transactional
    public IntentoResultadoDto responder(UsuarioActual u, long miembroId, IntentoPeticion peticion) {
        if (!u.esAdulto() && miembroId != u.miembroId()) {
            throw ErrorApi.noEncontrado();   // como en el resto de la API, un hijo no ve a los demás
        }
        Miembro m = familia.miembroDeLaFamilia(u, miembroId);
        if (m.getId() != u.miembroId()) {
            throw ErrorApi.prohibido("Cada miembro responde su propio cuestionario");
        }
        Cuestionario c = cuestionario(peticion.cuestionario());
        String destinatario = m.getRol() == Rol.HIJO ? "HIJO" : "ADULTO";
        if (!c.destinatario().equals(destinatario)) {
            throw ErrorApi.datosInvalidos("Ese cuestionario no es para este miembro");
        }
        Map<Momento, OffsetDateTime> hechos = new HashMap<>();
        jdbc.sql("SELECT momento, respondido_en FROM intento_cuestionario WHERE cuestionario_id = ? AND miembro_id = ?")
                .params(c.id(), m.getId())
                .query((rs, i) -> Map.entry(Momento.valueOf(rs.getString(1)),
                        rs.getObject(2, OffsetDateTime.class)))
                .list().forEach(e -> hechos.put(e.getKey(), e.getValue()));
        if (hechos.containsKey(peticion.momento())) {
            throw yaRespondido();
        }
        OffsetDateTime ahora = OffsetDateTime.now(reloj).withOffsetSameInstant(ZoneOffset.UTC);
        if (peticion.momento() == Momento.FINAL) {
            OffsetDateTime inicial = hechos.get(Momento.INICIAL);
            if (inicial == null) {
                throw ErrorApi.estadoInvalido("Primero hay que responder el cuestionario inicial");
            }
            if (inicial.plus(ESPERA_FINAL).isAfter(ahora)) {
                throw ErrorApi.estadoInvalido("El cuestionario final se responde al menos "
                        + ESPERA_FINAL.toDays() + " días después del inicial");
            }
        }

        List<Pregunta> preguntas = preguntas(c.id());
        Map<Long, Integer> elegidas = new HashMap<>();
        for (IntentoPeticion.Respuesta r : peticion.respuestas()) {
            if (elegidas.put(r.preguntaId(), r.opcion()) != null) {
                throw ErrorApi.datosInvalidos("La pregunta " + r.preguntaId() + " está respondida dos veces");
            }
        }
        Map<String, int[]> porArea = new TreeMap<>();
        int aciertos = 0;
        int total = 0;
        int[] habitos = new int[2];
        for (Pregunta p : preguntas) {
            Integer opcion = elegidas.remove(p.id());
            if (opcion == null) {
                throw ErrorApi.datosInvalidos("Falta responder la pregunta " + p.id());
            }
            if (opcion >= p.opciones().size()) {
                throw ErrorApi.datosInvalidos("La pregunta " + p.id() + " no tiene la opción " + opcion);
            }
            if (p.habito()) {
                habitos[0] += opcion;
                habitos[1] += p.opciones().size() - 1;
                continue;
            }
            total++;
            int[] area = porArea.computeIfAbsent(p.area(), a -> new int[2]);
            area[1]++;
            if (opcion.equals(p.correcta())) {
                area[0]++;
                aciertos++;
            }
        }
        if (!elegidas.isEmpty()) {
            throw ErrorApi.datosInvalidos("Hay respuestas a preguntas de otro cuestionario: " + elegidas.keySet());
        }

        long intentoId;
        try {
            intentoId = jdbc.sql("""
                    INSERT INTO intento_cuestionario (cuestionario_id, miembro_id, momento, aciertos, total, respondido_en)
                    VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")
                    .params(c.id(), m.getId(), peticion.momento().name(), aciertos, total, ahora)
                    .query(Long.class).single();
        } catch (DataIntegrityViolationException e) {
            if (RestriccionBd.es(e, "intento_momento_uq")) {
                throw yaRespondido();
            }
            throw e;
        }
        for (IntentoPeticion.Respuesta r : peticion.respuestas()) {
            jdbc.sql("INSERT INTO respuesta_cuestionario (intento_id, pregunta_id, opcion_elegida) VALUES (?, ?, ?)")
                    .params(intentoId, r.preguntaId(), r.opcion()).update();
        }
        return new IntentoResultadoDto(m.getId(), c.codigo(), peticion.momento(), aciertos, total,
                areas(porArea), habitos(habitos), ahora);
    }

    /** Resultados de los miembros activos; un hijo solo ve los suyos. */
    @Transactional(readOnly = true)
    public List<IntentoResultadoDto> resultados(UsuarioActual u) {
        record Fila(long intento, long miembro, String cuestionario, Momento momento, int aciertos, int total,
                OffsetDateTime respondido) {
        }
        List<Fila> filas = jdbc.sql("""
                SELECT i.id, i.miembro_id, c.codigo, i.momento, i.aciertos, i.total, i.respondido_en
                  FROM intento_cuestionario i
                  JOIN cuestionario c ON c.id = i.cuestionario_id
                  JOIN miembro m ON m.id = i.miembro_id
                 WHERE m.familia_id = ? AND m.dado_de_baja_en IS NULL AND (? OR m.id = ?)
                 ORDER BY i.miembro_id, c.codigo, i.momento DESC""")
                .params(u.familiaId(), u.esAdulto(), u.miembroId())
                .query((rs, i) -> new Fila(rs.getLong(1), rs.getLong(2), rs.getString(3),
                        Momento.valueOf(rs.getString(4)), rs.getInt(5), rs.getInt(6),
                        rs.getObject(7, OffsetDateTime.class)))
                .list();
        Map<Long, Map<String, int[]>> areas = new HashMap<>();
        Map<Long, int[]> habitos = new HashMap<>();
        jdbc.sql("""
                SELECT r.intento_id, sum(r.opcion_elegida), sum(jsonb_array_length(p.opciones) - 1)
                  FROM respuesta_cuestionario r
                  JOIN pregunta p ON p.id = r.pregunta_id
                  JOIN intento_cuestionario i ON i.id = r.intento_id
                  JOIN miembro m ON m.id = i.miembro_id
                 WHERE m.familia_id = ? AND (? OR m.id = ?) AND p.tipo = 'HABITO'
                 GROUP BY r.intento_id""")
                .params(u.familiaId(), u.esAdulto(), u.miembroId())
                .query(rs -> {
                    habitos.put(rs.getLong(1), new int[] {rs.getInt(2), rs.getInt(3)});
                });
        jdbc.sql("""
                SELECT r.intento_id, p.area_pisa, count(*), count(*) FILTER (WHERE r.opcion_elegida = p.opcion_correcta)
                  FROM respuesta_cuestionario r
                  JOIN pregunta p ON p.id = r.pregunta_id
                  JOIN intento_cuestionario i ON i.id = r.intento_id
                  JOIN miembro m ON m.id = i.miembro_id
                 WHERE m.familia_id = ? AND (? OR m.id = ?) AND p.tipo = 'CONOCIMIENTO'
                 GROUP BY r.intento_id, p.area_pisa""")
                .params(u.familiaId(), u.esAdulto(), u.miembroId())
                .query(rs -> {
                    areas.computeIfAbsent(rs.getLong(1), k -> new TreeMap<>())
                            .put(rs.getString(2), new int[] {rs.getInt(4), rs.getInt(3)});
                });
        List<IntentoResultadoDto> resultado = new ArrayList<>();
        for (Fila f : filas) {
            resultado.add(new IntentoResultadoDto(f.miembro(), f.cuestionario(), f.momento(), f.aciertos(), f.total(),
                    areas(areas.getOrDefault(f.intento(), Map.of())), habitos(habitos.get(f.intento())),
                    f.respondido()));
        }
        return resultado;
    }

    private Cuestionario cuestionario(String codigo) {
        return jdbc.sql("SELECT id, codigo, titulo, destinatario FROM cuestionario WHERE codigo = ?")
                .param(codigo)
                .query((rs, i) -> new Cuestionario(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)))
                .optional()
                .orElseThrow(ErrorApi::noEncontrado);
    }

    private List<Pregunta> preguntas(long cuestionarioId) {
        return jdbc.sql("""
                SELECT id, enunciado, area_pisa, tipo, ARRAY(SELECT jsonb_array_elements_text(opciones)),
                       opcion_correcta
                  FROM pregunta WHERE cuestionario_id = ? ORDER BY orden""")
                .param(cuestionarioId)
                .query((rs, i) -> new Pregunta(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        textos(rs.getArray(5)), rs.getObject(6, Integer.class)))
                .list();
    }

    private static List<String> textos(Array array) throws SQLException {
        return List.copyOf(Arrays.asList((String[]) array.getArray()));
    }

    private static Map<String, IntentoResultadoDto.Area> areas(Map<String, int[]> cuentas) {
        Map<String, IntentoResultadoDto.Area> areas = new LinkedHashMap<>();
        cuentas.forEach((area, c) -> areas.put(area, new IntentoResultadoDto.Area(c[0], c[1])));
        return areas;
    }

    /** null si el cuestionario no tiene preguntas de hábito. */
    private static IntentoResultadoDto.Habitos habitos(int[] puntos) {
        return puntos == null || puntos[1] == 0 ? null : new IntentoResultadoDto.Habitos(puntos[0], puntos[1]);
    }

    private static ErrorApi yaRespondido() {
        return new ErrorApi(CodigoError.YA_RESPONDIDO, "Ese cuestionario ya está respondido");
    }
}
