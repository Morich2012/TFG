package es.upm.tfg.progreso;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Esquema {@code EventoExperiencia}: de dónde sale cada punto (RF-22). {@code descripcion} lo
 * explica para el hijo («Tarea: Hacer la cama», «Logro: Hucha estrenada»).
 */
public record EventoExperienciaDto(int puntos, String motivo, String descripcion, OffsetDateTime creadoEn) {

    /** Esquema {@code PaginaEventosExperiencia}. */
    public record Pagina(List<EventoExperienciaDto> contenido, int pagina, long totalElementos) {
    }
}
