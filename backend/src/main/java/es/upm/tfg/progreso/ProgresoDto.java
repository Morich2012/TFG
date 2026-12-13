package es.upm.tfg.progreso;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Esquema {@code Progreso} (RF-22, RF-23, RF-34). {@code logros} trae el catálogo entero: los
 * conseguidos con su fecha y los demás con {@code conseguidoEn} a {@code null}, para que la app
 * enseñe también lo que falta.
 */
public record ProgresoDto(long miembroId, int nivel, int experiencia, int experienciaNivelActual,
        int experienciaSiguienteNivel, Integer etapa, Integer etapaFijada, String nombreEtapa,
        List<LogroConseguido> logros) {

    public record LogroConseguido(String codigo, String nombre, String descripcion, String concepto,
            String areaPisa, String icono, OffsetDateTime conseguidoEn) {
    }
}
