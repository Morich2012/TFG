package es.upm.tfg.aprende;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.progreso.MecanicaMiembroDto;
import es.upm.tfg.progreso.ServicioExperiencia;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;
import es.upm.tfg.tareas.ServicioAsignaciones;

/**
 * Aprende (RF-29 a RF-33, RF-45, RF-49 a RF-51): vídeos cortos sobre cada concepto con una pregunta
 * para comprobar que se ha entendido. Un hijo ve los vídeos de las mecánicas que ya tiene
 * desbloqueadas, los que le recomienda un adulto y los de sus tareas de ver un vídeo; nunca los que
 * su familia ha ocultado. El primer acierto de cada vídeo da experiencia y cinco, el logro
 * «Mente curiosa». Solo se guarda el identificador de YouTube: la app los abre con youtube-nocookie.
 */
@Service
@Transactional
public class ServicioVideos {

    static final int PUNTOS = 10;
    static final int ACIERTOS_LOGRO = 5;
    static final String LOGRO = "MENTE_CURIOSA";

    /** watch?v=ID, youtu.be/ID, embed/ID, shorts/ID o el identificador solo. */
    private static final Pattern YOUTUBE = Pattern.compile(
            "^(?:https?://)?(?:(?:www\\.|m\\.)?youtube(?:-nocookie)?\\.com/(?:watch\\?(?:.*&)?v=|embed/|shorts/|live/)"
                    + "|youtu\\.be/)?([A-Za-z0-9_-]{11})(?:[?&#/].*)?$");

    private final JdbcClient jdbc;
    private final ServicioMecanicas mecanicas;
    private final ServicioExperiencia experiencia;
    private final ServicioAsignaciones asignaciones;

    public ServicioVideos(JdbcClient jdbc, ServicioMecanicas mecanicas, ServicioExperiencia experiencia,
            ServicioAsignaciones asignaciones) {
        this.jdbc = jdbc;
        this.mecanicas = mecanicas;
        this.experiencia = experiencia;
        this.asignaciones = asignaciones;
    }

    /** El identificador de 11 caracteres de un enlace de YouTube, o null si no lo es. */
    static String youtubeId(String enlace) {
        Matcher m = YOUTUBE.matcher(enlace.strip());
        return m.matches() ? m.group(1) : null;
    }

    /**
     * Los vídeos de la familia y del catálogo. Para un hijo, solo los que puede ver, con los
     * recomendados primero. Un adulto los ve todos (también los ocultos) y, con {@code hijoId}, cómo
     * van para ese hijo.
     */
    @Transactional(readOnly = true)
    public List<VideoDto> listar(UsuarioActual u, Long hijoId) {
        Long miembro = u.esAdulto() ? hijoId : Long.valueOf(u.miembroId());
        if (miembro != null) {
            comprobarHijo(u, miembro);
        }
        List<VideoDto> todos = consultar(u.familiaId(), miembro, null);
        if (u.esAdulto()) {
            return todos;
        }
        Set<String> desbloqueadas = mecanicas.listar(u, u.miembroId()).stream()
                .filter(m -> m.estado() == MecanicaMiembroDto.EstadoMecanica.DESBLOQUEADA)
                .map(MecanicaMiembroDto::codigo).collect(Collectors.toSet());
        Set<Long> deTareas = videosDeTareas(u);
        List<VideoDto> visibles = new ArrayList<>();
        for (VideoDto v : todos) {
            if (!v.oculto() && (v.recomendado() || desbloqueadas.contains(v.mecanica()) || deTareas.contains(v.id()))) {
                visibles.add(v);
            }
        }
        visibles.sort(Comparator.comparing((VideoDto v) -> !v.recomendado() && !deTareas.contains(v.id())));
        return visibles;
    }

    /** Un adulto añade un vídeo para su familia (RF-49). */
    public VideoDto crear(UsuarioActual u, VideoPeticion p) {
        String id = youtubeId(p.enlace());
        if (id == null) {
            throw ErrorApi.datosInvalidos("El enlace no es de un vídeo de YouTube");
        }
        boolean existeMecanica = jdbc.sql("SELECT count(*) FROM mecanica WHERE codigo = ?").param(p.mecanica())
                .query(Long.class).single() > 0;
        if (!existeMecanica) {
            throw ErrorApi.datosInvalidos("No existe esa mecánica");
        }
        boolean conPregunta = p.pregunta() != null && !p.pregunta().isBlank();
        boolean conRespuestas = p.respuestaCorrecta() != null && !p.respuestaCorrecta().isBlank()
                && p.respuestasIncorrectas() != null;
        if (conPregunta != conRespuestas) {
            throw ErrorApi.datosInvalidos("La pregunta necesita la respuesta correcta y dos incorrectas");
        }
        if (conPregunta) {
            Set<String> distintas = new java.util.HashSet<>(p.respuestasIncorrectas());
            distintas.add(p.respuestaCorrecta());
            if (distintas.size() != 3) {
                throw ErrorApi.datosInvalidos("Las tres respuestas tienen que ser distintas");
            }
        }
        long nuevo;
        try {
            nuevo = jdbc.sql("""
                    INSERT INTO video (familia_id, mecanica_codigo, youtube_id, titulo, pregunta, respuesta_correcta,
                                       respuesta_mal_1, respuesta_mal_2, creado_por)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                    .params(u.familiaId(), p.mecanica(), id, p.titulo().strip(),
                            conPregunta ? p.pregunta().strip() : null,
                            conPregunta ? p.respuestaCorrecta().strip() : null,
                            conPregunta ? p.respuestasIncorrectas().get(0).strip() : null,
                            conPregunta ? p.respuestasIncorrectas().get(1).strip() : null, u.miembroId())
                    .query(Long.class).single();
        } catch (DuplicateKeyException e) {
            throw ErrorApi.estadoInvalido("Ese vídeo ya está en Aprende");
        }
        return consultar(u.familiaId(), null, nuevo).get(0);
    }

    /** Borra un vídeo de la familia. Los del catálogo no se borran: se ocultan. */
    public void borrar(UsuarioActual u, long videoId) {
        Long familia = familiaDelVideo(u, videoId);
        if (familia == null) {
            throw ErrorApi.estadoInvalido("Los vídeos de la app no se borran: puedes ocultarlo");
        }
        jdbc.sql("DELETE FROM video WHERE id = ? AND familia_id = ?").params(videoId, u.familiaId()).update();
    }

    /** Oculta o vuelve a enseñar un vídeo a los hijos de la familia (RF-50). */
    public VideoDto ocultar(UsuarioActual u, long videoId, boolean oculto) {
        familiaDelVideo(u, videoId);
        if (oculto) {
            jdbc.sql("INSERT INTO video_oculto (familia_id, video_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
                    .params(u.familiaId(), videoId).update();
        } else {
            jdbc.sql("DELETE FROM video_oculto WHERE familia_id = ? AND video_id = ?").params(u.familiaId(), videoId)
                    .update();
        }
        return consultar(u.familiaId(), null, videoId).get(0);
    }

    /** Recomienda (o deja de recomendar) un vídeo a un hijo (RF-50): lo ve aunque no tenga la mecánica. */
    public VideoDto recomendar(UsuarioActual u, long videoId, long hijoId, boolean recomendar) {
        familiaDelVideo(u, videoId);
        comprobarHijo(u, hijoId);
        if (recomendar) {
            jdbc.sql("""
                    INSERT INTO video_recomendado (familia_id, video_id, hijo_id, recomendado_por) VALUES (?, ?, ?, ?)
                    ON CONFLICT DO NOTHING""").params(u.familiaId(), videoId, hijoId, u.miembroId()).update();
        } else {
            jdbc.sql("DELETE FROM video_recomendado WHERE video_id = ? AND hijo_id = ?").params(videoId, hijoId)
                    .update();
        }
        return consultar(u.familiaId(), hijoId, videoId).get(0);
    }

    /**
     * El hijo ha visto un vídeo y, si tiene pregunta, responde (RF-30, RF-31). Puede volver a
     * intentarlo; solo el primer acierto da experiencia. Al acertar (o al verlo, si no tiene
     * pregunta) se entregan solas sus tareas de ver ese vídeo (RF-51).
     */
    public VisualizacionDto ver(UsuarioActual u, long videoId, String respuesta) {
        boolean visible = listar(u, null).stream().anyMatch(v -> v.id() == videoId);
        if (!visible) {
            throw ErrorApi.noEncontrado();
        }
        Map<String, Object> v = jdbc.sql("SELECT pregunta, respuesta_correcta FROM video WHERE id = ?").param(videoId)
                .query().singleRow();
        boolean conPregunta = v.get("pregunta") != null;
        if (conPregunta && (respuesta == null || respuesta.isBlank())) {
            // Solo lo ha visto: se apunta, sin responder todavía.
            jdbc.sql("""
                    INSERT INTO visualizacion (familia_id, video_id, miembro_id) VALUES (?, ?, ?)
                    ON CONFLICT (video_id, miembro_id) DO UPDATE SET vista_en = now()""")
                    .params(u.familiaId(), videoId, u.miembroId()).update();
            return estado(u, videoId, 0, 0);
        }
        boolean acertada = !conPregunta || v.get("respuesta_correcta").equals(respuesta.strip());
        jdbc.sql("""
                INSERT INTO visualizacion (familia_id, video_id, miembro_id, intentos, acertada_en)
                VALUES (?, ?, ?, ?, CASE WHEN ? THEN now() END)
                ON CONFLICT (video_id, miembro_id) DO UPDATE
                   SET vista_en = now(), intentos = visualizacion.intentos + EXCLUDED.intentos,
                       acertada_en = COALESCE(visualizacion.acertada_en, EXCLUDED.acertada_en)""")
                .params(u.familiaId(), videoId, u.miembroId(), conPregunta ? 1 : 0, acertada).update();
        int puntos = 0;
        int entregadas = 0;
        if (acertada) {
            if (conPregunta && experiencia.ganar(u.familiaId(), u.miembroId(), "VIDEO_ACERTADO", PUNTOS, "VIDEO",
                    videoId)) {
                puntos = PUNTOS;
                long aciertos = jdbc.sql("""
                        SELECT count(*) FROM visualizacion vi JOIN video vd ON vd.id = vi.video_id
                         WHERE vi.miembro_id = ? AND vi.acertada_en IS NOT NULL AND vd.pregunta IS NOT NULL""")
                        .param(u.miembroId()).query(Long.class).single();
                if (aciertos >= ACIERTOS_LOGRO) {
                    experiencia.conceder(u.familiaId(), u.miembroId(), LOGRO);
                }
            }
            entregadas = asignaciones.entregarPorVideo(u, videoId);
        }
        return new VisualizacionDto(videoId, acertada, intentos(u, videoId), puntos, entregadas);
    }

    private VisualizacionDto estado(UsuarioActual u, long videoId, int puntos, int entregadas) {
        boolean acertada = jdbc.sql("""
                SELECT count(*) FROM visualizacion WHERE video_id = ? AND miembro_id = ? AND acertada_en IS NOT NULL""")
                .params(videoId, u.miembroId()).query(Long.class).single() > 0;
        return new VisualizacionDto(videoId, acertada, intentos(u, videoId), puntos, entregadas);
    }

    private int intentos(UsuarioActual u, long videoId) {
        return jdbc.sql("SELECT intentos FROM visualizacion WHERE video_id = ? AND miembro_id = ?")
                .params(videoId, u.miembroId()).query(Integer.class).optional().orElse(0);
    }

    /** La familia dueña del vídeo (null si es del catálogo); 404 si no lo puede ver esta familia. */
    private Long familiaDelVideo(UsuarioActual u, long videoId) {
        List<Map<String, Object>> filas = jdbc.sql(
                "SELECT familia_id FROM video WHERE id = ? AND (familia_id IS NULL OR familia_id = ?)")
                .params(videoId, u.familiaId()).query().listOfRows();
        if (filas.isEmpty()) {
            throw ErrorApi.noEncontrado();
        }
        Object f = filas.get(0).get("familia_id");
        return f == null ? null : ((Number) f).longValue();
    }

    private void comprobarHijo(UsuarioActual u, long hijoId) {
        boolean esHijo = jdbc.sql("SELECT count(*) FROM miembro WHERE id = ? AND familia_id = ? AND rol = 'HIJO'")
                .params(hijoId, u.familiaId()).query(Long.class).single() > 0;
        if (!esHijo || (!u.esAdulto() && hijoId != u.miembroId())) {
            throw ErrorApi.noEncontrado();
        }
    }

    private Set<Long> videosDeTareas(UsuarioActual u) {
        return Set.copyOf(jdbc.sql("""
                SELECT DISTINCT t.video_id FROM tarea t JOIN tarea_hijo th ON th.tarea_id = t.id
                 WHERE t.familia_id = ? AND th.hijo_id = ? AND t.video_id IS NOT NULL AND t.archivada_en IS NULL""")
                .params(u.familiaId(), u.miembroId()).query(Long.class).list());
    }

    private List<VideoDto> consultar(long familiaId, Long miembro, Long soloVideo) {
        Map<String, Object> p = new HashMap<>();
        p.put("familia", familiaId);
        p.put("miembro", miembro == null ? -1L : miembro);
        StringBuilder sql = new StringBuilder("""
                SELECT v.id, v.familia_id, v.mecanica_codigo, m.nombre AS mecanica_nombre, m.concepto, v.youtube_id,
                       v.titulo, v.canal, v.pregunta, v.respuesta_correcta, v.respuesta_mal_1, v.respuesta_mal_2,
                       o.video_id IS NOT NULL AS oculto, r.video_id IS NOT NULL AS recomendado,
                       vi.id IS NOT NULL AS visto, vi.acertada_en IS NOT NULL AS acertado
                  FROM video v
                  JOIN mecanica m ON m.codigo = v.mecanica_codigo
                  LEFT JOIN video_oculto o ON o.video_id = v.id AND o.familia_id = :familia
                  LEFT JOIN video_recomendado r ON r.video_id = v.id AND r.hijo_id = :miembro
                  LEFT JOIN visualizacion vi ON vi.video_id = v.id AND vi.miembro_id = :miembro
                 WHERE (v.familia_id IS NULL OR v.familia_id = :familia)""");
        if (soloVideo != null) {
            sql.append(" AND v.id = :video");
            p.put("video", soloVideo);
        } else {
            // Los retirados del catálogo (V26) ya no salen, salvo los de una tarea de verlos que siga
            // abierta en la familia, para que se pueda cumplir. Lo que ya se vio de ellos se conserva.
            sql.append("""
                     AND (v.retirado_en IS NULL OR v.id IN (SELECT t.video_id FROM tarea t
                          WHERE t.familia_id = :familia AND t.video_id IS NOT NULL AND t.archivada_en IS NULL))""");
        }
        sql.append(" ORDER BY m.etapa, m.nivel_minimo, m.codigo, v.familia_id NULLS FIRST, v.id");
        return jdbc.sql(sql.toString()).params(p).query(ServicioVideos::dto).list();
    }

    private static VideoDto dto(ResultSet rs, int fila) throws SQLException {
        VideoDto.Pregunta pregunta = null;
        if (rs.getString("pregunta") != null) {
            List<String> respuestas = new ArrayList<>(List.of(rs.getString("respuesta_correcta"),
                    rs.getString("respuesta_mal_1"), rs.getString("respuesta_mal_2")));
            // En orden alfabético: así la correcta no va siempre en el mismo sitio y no se deduce del orden.
            respuestas.sort(String.CASE_INSENSITIVE_ORDER);
            pregunta = new VideoDto.Pregunta(rs.getString("pregunta"), respuestas);
        }
        return new VideoDto(rs.getLong("id"), rs.getString("mecanica_codigo"), rs.getString("mecanica_nombre"),
                rs.getString("concepto"), rs.getString("youtube_id"), rs.getString("titulo"), rs.getString("canal"),
                rs.getObject("familia_id") != null, rs.getBoolean("oculto"), rs.getBoolean("recomendado"), pregunta,
                rs.getBoolean("visto"), rs.getBoolean("acertado"));
    }
}
