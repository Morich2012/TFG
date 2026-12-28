package es.upm.tfg.progreso;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.ServicioEtapas;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.progreso.ProgresoDto.LogroConseguido;
import es.upm.tfg.seguridad.UsuarioActual;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nivel, experiencia, etapa y logros de un miembro (RF-22, RF-23, RF-34) e hitos de la familia (RF-43). */
@Service
public class ServicioProgreso {

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final ServicioEtapas etapas;
    private final ServicioMecanicas mecanicas;

    public ServicioProgreso(JdbcClient jdbc, ServicioFamilia familia, ServicioEtapas etapas,
            ServicioMecanicas mecanicas) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.etapas = etapas;
        this.mecanicas = mecanicas;
    }

    @Transactional(readOnly = true)
    public ProgresoDto obtener(UsuarioActual u, long miembroId) {
        return progreso(mecanicas.visible(u, miembroId));
    }

    /** De dónde sale cada punto, lo más reciente primero. */
    @Transactional(readOnly = true)
    public EventoExperienciaDto.Pagina historial(UsuarioActual u, long miembroId, int pagina, int tamano) {
        Miembro m = mecanicas.visible(u, miembroId);
        long total = jdbc.sql("SELECT count(*) FROM evento_experiencia WHERE miembro_id = ?").param(m.getId())
                .query(Long.class).single();
        List<EventoExperienciaDto> contenido = jdbc.sql("""
                SELECT e.puntos, e.motivo, e.creado_en, t.titulo AS tarea, c.nombre AS hucha, l.nombre AS logro
                  FROM evento_experiencia e
                  LEFT JOIN asignacion_tarea a ON e.origen_tipo = 'ASIGNACION' AND a.id = e.origen_id
                  LEFT JOIN tarea t ON t.id = a.tarea_id
                  LEFT JOIN cuenta c ON e.origen_tipo = 'HUCHA' AND c.id = e.origen_id
                  LEFT JOIN logro l ON e.motivo = 'LOGRO_' || l.codigo
                 WHERE e.miembro_id = ?
                 ORDER BY e.creado_en DESC, e.id DESC
                 LIMIT ? OFFSET ?""")
                .params(m.getId(), tamano, (long) pagina * tamano)
                .query((rs, i) -> new EventoExperienciaDto(rs.getInt("puntos"), rs.getString("motivo"),
                        descripcion(rs), rs.getObject("creado_en", OffsetDateTime.class)))
                .list();
        return new EventoExperienciaDto.Pagina(contenido, pagina, total);
    }

    /**
     * Cada logro con quién lo tiene y a quién le falta entre los miembros activos que pueden
     * conseguirlo (los de hijos, los hijos; los de adultos, los adultos). Lo ve toda la familia.
     */
    @Transactional(readOnly = true)
    public List<HitoFamiliarDto> hitos(UsuarioActual u) {
        record Fila(long id, boolean adulto) {
        }
        List<Fila> miembros = jdbc.sql("""
                SELECT id, rol <> 'HIJO' FROM miembro
                 WHERE familia_id = ? AND dado_de_baja_en IS NULL ORDER BY id""")
                .param(u.familiaId())
                .query((rs, i) -> new Fila(rs.getLong(1), rs.getBoolean(2))).list();
        Map<String, List<Long>> conseguidos = new LinkedHashMap<>();
        jdbc.sql("""
                SELECT lm.logro_codigo, lm.miembro_id FROM logro_miembro lm JOIN miembro m ON m.id = lm.miembro_id
                 WHERE m.familia_id = ? AND m.dado_de_baja_en IS NULL ORDER BY lm.conseguido_en, lm.miembro_id""")
                .param(u.familiaId())
                .query((rs, i) -> Map.entry(rs.getString(1), rs.getLong(2))).list()
                .forEach(e -> conseguidos.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return jdbc.sql("""
                SELECT codigo, nombre, descripcion, concepto, area_pisa, icono, para_adultos
                  FROM logro ORDER BY para_adultos, puntos, codigo""")
                .query((rs, i) -> {
                    LogroConseguido logro = new LogroConseguido(rs.getString(1), rs.getString(2), rs.getString(3),
                            rs.getString(4), rs.getString(5), rs.getString(6), null);
                    boolean paraAdultos = rs.getBoolean(7);
                    List<Long> tienen = conseguidos.getOrDefault(logro.codigo(), List.of());
                    List<Long> faltan = miembros.stream()
                            .filter(f -> f.adulto() == paraAdultos && !tienen.contains(f.id()))
                            .map(Fila::id).toList();
                    return new HitoFamiliarDto(logro, tienen, faltan);
                })
                .list();
    }

    private static String descripcion(ResultSet rs) throws SQLException {
        String motivo = rs.getString("motivo");
        if (rs.getString("logro") != null) {
            return "Logro: " + rs.getString("logro");
        }
        return switch (motivo) {
            case MotorExperiencia.TAREA_APROBADA ->
                rs.getString("tarea") == null ? "Tarea aprobada" : "Tarea: " + rs.getString("tarea");
            case MotorExperiencia.AHORRO_SEMANAL -> "Has ahorrado esta semana";
            case MotorExperiencia.META_CUMPLIDA ->
                rs.getString("hucha") == null ? "Meta cumplida" : "Meta cumplida: " + rs.getString("hucha");
            case MotorExperiencia.INTERES_COBRADO -> "Tus ahorros han dado interés";
            case MotorExperiencia.PRESUPUESTO_CUMPLIDO -> "Semana dentro del presupuesto";
            case MotorExperiencia.RETO_SUPERADO -> "Reto superado";
            case MotorExperiencia.ESPERA_CUMPLIDA -> "Has esperado hasta la fecha de tu hucha";
            case "VIDEO_ACERTADO" -> "Pregunta de un vídeo acertada";
            case "COMPARACION_ACERTADA" -> "Comparación de precios acertada";
            // Nunca el código interno: si aparece un motivo nuevo sin frase, una genérica.
            default -> "Puntos ganados";
        };
    }

    /** Los padres fijan la etapa de un hijo, o la devuelven a automática con {@code null} (RF-34). */
    @Transactional
    public ProgresoDto fijarEtapa(UsuarioActual u, long miembroId, Integer etapaFijada) {
        Miembro m = familia.miembroDeLaFamilia(u, miembroId);
        if (m.getRol().esAdulto()) {
            throw ErrorApi.datosInvalidos("La etapa solo es para los hijos");
        }
        m.setEtapaFijada(etapaFijada == null ? null : etapaFijada.shortValue());
        return progreso(m);
    }

    private ProgresoDto progreso(Miembro m) {
        int nivel = m.getNivel();
        Integer etapa = etapas.etapaDe(m);
        return new ProgresoDto(m.getId(), nivel, m.getExperiencia(), CurvaNiveles.experienciaPara(nivel),
                CurvaNiveles.experienciaPara(nivel + 1), etapa,
                m.getEtapaFijada() == null ? null : m.getEtapaFijada().intValue(),
                etapa == null ? null : etapas.etapa(etapa).nombre(), logros(m));
    }

    /** El catálogo de logros de su tipo (de hijo o de adulto), con la fecha de los conseguidos. */
    private List<LogroConseguido> logros(Miembro m) {
        return jdbc.sql("""
                SELECT l.codigo, l.nombre, l.descripcion, l.concepto, l.area_pisa, l.icono, lm.conseguido_en
                  FROM logro l
                  LEFT JOIN logro_miembro lm ON lm.logro_codigo = l.codigo AND lm.miembro_id = ?
                 WHERE l.para_adultos = ?
                 ORDER BY lm.conseguido_en NULLS LAST, l.puntos, l.codigo""")
                .params(m.getId(), m.getRol().esAdulto())
                .query((rs, i) -> new LogroConseguido(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getObject(7, OffsetDateTime.class)))
                .list();
    }
}
