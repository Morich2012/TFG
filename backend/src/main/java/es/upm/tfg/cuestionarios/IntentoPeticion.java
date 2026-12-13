package es.upm.tfg.cuestionarios;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Esquema {@code IntentoPeticion}: una opción por pregunta. */
public record IntentoPeticion(@NotBlank String cuestionario, @NotNull Momento momento,
        @NotEmpty List<@Valid @NotNull Respuesta> respuestas) {

    public record Respuesta(@NotNull Long preguntaId, @NotNull @Min(0) Integer opcion) {
    }
}
