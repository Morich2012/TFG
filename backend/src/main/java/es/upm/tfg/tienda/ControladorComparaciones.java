package es.upm.tfg.tienda;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** La comparación de precios del día (etiqueta Tienda). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/comparaciones")
@Tag(name = "Tienda")
public class ControladorComparaciones {

    private final ServicioComparaciones comparaciones;

    public ControladorComparaciones(ServicioComparaciones comparaciones) {
        this.comparaciones = comparaciones;
    }

    @GetMapping("/hoy")
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("COMPARAR_PRECIOS")
    public ComparacionDto obtenerComparacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return comparaciones.deHoy(UsuarioActual.de(jwt, familiaId));
    }

    @PutMapping("/{comparacionId}/respuesta")
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("COMPARAR_PRECIOS")
    public ComparacionDto responderComparacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long comparacionId, @Valid @RequestBody RespuestaComparacionPeticion peticion) {
        return comparaciones.responder(UsuarioActual.de(jwt, familiaId), comparacionId, peticion.respuesta());
    }
}
