package es.upm.tfg.presupuesto;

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

/**
 * Presupuesto semanal de un hijo (RF-21):
 * {@code /familias/{familiaId}/miembros/{miembroId}/presupuestos/{semana}}, donde la semana es su
 * lunes (AAAA-MM-DD) o {@code actual}.
 */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/miembros/{miembroId}/presupuestos/{semana}")
@Tag(name = "Presupuesto")
public class ControladorPresupuestos {

    private final ServicioPresupuestos presupuestos;

    public ControladorPresupuestos(ServicioPresupuestos presupuestos) {
        this.presupuestos = presupuestos;
    }

    @GetMapping
    public PresupuestoDto obtenerPresupuesto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @PathVariable String semana) {
        return presupuestos.obtener(UsuarioActual.de(jwt, familiaId), miembroId, semana);
    }

    @PutMapping
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("PRESUPUESTO")
    public PresupuestoDto definirPresupuesto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @PathVariable String semana,
            @Valid @RequestBody DefinirPresupuestoDto presupuesto) {
        return presupuestos.definir(UsuarioActual.de(jwt, familiaId), miembroId, semana, presupuesto);
    }
}
