package es.upm.tfg.retos;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Cuerpo de {@code proponerReto}. Sin semana, la actual. */
public record NuevoRetoDto(@NotNull Long hijoId, @NotNull TipoReto tipo, @Positive Long objetivo, Long categoriaId,
        LocalDate semana, @NotNull @Positive @Max(100_000) Long recompensa) {
}
