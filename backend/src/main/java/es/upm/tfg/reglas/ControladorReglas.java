package es.upm.tfg.reglas;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Reglas automáticas de la familia (etiqueta Reglas). En la iteración 3, el interés de las huchas. */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/reglas")
@Tag(name = "Reglas")
public class ControladorReglas {

    private final ServicioIntereses intereses;

    public ControladorReglas(ServicioIntereses intereses) {
        this.intereses = intereses;
    }

    @GetMapping("/interes")
    public ReglaInteresDto obtenerInteres(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return intereses.obtener(UsuarioActual.de(jwt, familiaId));
    }

    @PutMapping("/interes")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ReglaInteresDto configurarInteres(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody ReglaInteresDto regla) {
        return intereses.configurar(UsuarioActual.de(jwt, familiaId), regla);
    }
}
