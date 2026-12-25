package es.upm.tfg.reglas;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.cuentas.CantidadPeticion;
import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

/** Adelantos de paga (etiqueta Reglas). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/adelantos")
@Tag(name = "Reglas")
public class ControladorAdelantos {

    private final ServicioAdelantos adelantos;

    public ControladorAdelantos(ServicioAdelantos adelantos) {
        this.adelantos = adelantos;
    }

    @PostMapping
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("ADELANTO_PAGA")
    public ResponseEntity<AdelantoDto> pedirAdelanto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody CantidadPeticion peticion) {
        AdelantoDto a = adelantos.pedir(UsuarioActual.de(jwt, familiaId), peticion.cantidad());
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/adelantos/" + a.id())).body(a);
    }

    @GetMapping
    public List<AdelantoDto> listarAdelantos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(defaultValue = "PEDIDO") @Pattern(regexp = "PEDIDO|APROBADO|RECHAZADO|DEVUELTO") String estado) {
        return adelantos.listar(UsuarioActual.de(jwt, familiaId), estado);
    }

    @PutMapping("/{adelantoId}/resolucion")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public AdelantoDto resolverAdelanto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long adelantoId, @Valid @RequestBody ResolucionAdelantoPeticion peticion) {
        return adelantos.resolver(UsuarioActual.de(jwt, familiaId), adelantoId, peticion.aprobado());
    }
}
