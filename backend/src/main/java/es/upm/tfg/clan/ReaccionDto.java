package es.upm.tfg.clan;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Cuerpo de {@code reaccionarMuro}: uno de los cuatro emojis fijos. */
public record ReaccionDto(@NotNull @Pattern(regexp = "APLAUSO|CORAZON|RISA|FUERZA") String emoji) {
}
