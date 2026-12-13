package es.upm.tfg.cuestionarios;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cuestionario de conocimientos (RF-44): {@code /cuestionarios/{codigo}},
 * {@code /familias/{familiaId}/miembros/{miembroId}/intentos-cuestionario} y
 * {@code /familias/{familiaId}/resultados-cuestionarios}.
 */
@RestController
@Tag(name = "Cuestionarios")
public class ControladorCuestionarios {

    private final ServicioCuestionarios cuestionarios;

    public ControladorCuestionarios(ServicioCuestionarios cuestionarios) {
        this.cuestionarios = cuestionarios;
    }

    @GetMapping("/api/v1/cuestionarios/{codigo}")
    public CuestionarioDto obtenerCuestionario(@PathVariable String codigo) {
        return cuestionarios.obtener(codigo);
    }

    @PostMapping("/api/v1/familias/{familiaId}/miembros/{miembroId}/intentos-cuestionario")
    @ResponseStatus(HttpStatus.CREATED)
    public IntentoResultadoDto responderCuestionario(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @Valid @RequestBody IntentoPeticion peticion) {
        return cuestionarios.responder(UsuarioActual.de(jwt, familiaId), miembroId, peticion);
    }

    /** Los adultos ven los de toda la familia; un hijo, solo los suyos (para saber cuál le toca). */
    @GetMapping("/api/v1/familias/{familiaId}/resultados-cuestionarios")
    public List<IntentoResultadoDto> resultadosCuestionarios(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId) {
        return cuestionarios.resultados(UsuarioActual.de(jwt, familiaId));
    }
}
