package es.upm.tfg.progreso;

import es.upm.tfg.progreso.ProgresoDto.LogroConseguido;
import java.util.List;

/**
 * Esquema {@code HitoFamiliar} (RF-43): quién tiene cada logro y a quién le falta, sin ranking de
 * puntos. {@code logro.conseguidoEn} va a {@code null}: cada miembro tiene su fecha.
 */
public record HitoFamiliarDto(LogroConseguido logro, List<Long> conseguidoPor, List<Long> faltan) {
}
