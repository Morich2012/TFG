package es.upm.tfg.progreso;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Esquema {@code Progreso} (RF-22, RF-23, RF-34). {@code logros} trae el catálogo entero: los
 * conseguidos con su fecha y los demás con {@code conseguidoEn} a {@code null}, para que la app
 * enseñe también lo que falta. Cada logro dice lo que da ({@code puntos} de experiencia y las
 * {@code bellotas} que pagan los padres, V27) y, si se consigue poco a poco, por dónde va
 * ({@code progreso} de {@code meta}: 3 de 10 semanas). En los hitos de la familia van a {@code null}
 * (no salen): ahí no se comparan puntos entre hermanos.
 */
public record ProgresoDto(long miembroId, int nivel, int experiencia, int experienciaNivelActual,
        int experienciaSiguienteNivel, Integer etapa, Integer etapaFijada, String nombreEtapa,
        List<LogroConseguido> logros) {

    public record LogroConseguido(String codigo, String nombre, String descripcion, String concepto,
            String areaPisa, String icono, OffsetDateTime conseguidoEn, Integer puntos, Integer bellotas, Integer progreso,
            Integer meta) {
    }

    /** Respuesta de {@code PUT .../lecciones/{mecanica}}: la experiencia ganada ahora (0 si ya la tenía). */
    public record LeccionDto(String mecanica, int puntos, ProgresoDto progreso) {
    }
}
