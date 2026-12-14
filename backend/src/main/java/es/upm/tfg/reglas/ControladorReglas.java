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

/** Reglas automáticas de la familia (etiqueta Reglas): el interés de las huchas y la inflación de la tienda. */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/reglas")
@Tag(name = "Reglas")
public class ControladorReglas {

    private final ServicioIntereses intereses;
    private final ServicioInflacion inflacion;

    public ControladorReglas(ServicioIntereses intereses, ServicioInflacion inflacion) {
        this.intereses = intereses;
        this.inflacion = inflacion;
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

    @GetMapping("/inflacion")
    public ReglaInflacionDto obtenerInflacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return inflacion.obtener(UsuarioActual.de(jwt, familiaId));
    }

    @PutMapping("/inflacion")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ReglaInflacionDto configurarInflacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody ReglaInflacionDto regla) {
        return inflacion.configurar(UsuarioActual.de(jwt, familiaId), regla);
    }
}
