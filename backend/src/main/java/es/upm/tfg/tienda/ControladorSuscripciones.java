package es.upm.tfg.tienda;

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

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

/** Suscripciones semanales a recompensas (etiqueta Tienda). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/suscripciones")
@Tag(name = "Tienda")
public class ControladorSuscripciones {

    private final ServicioSuscripciones suscripciones;

    public ControladorSuscripciones(ServicioSuscripciones suscripciones) {
        this.suscripciones = suscripciones;
    }

    @PostMapping
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("SUSCRIPCIONES")
    public ResponseEntity<SuscripcionDto> suscribirse(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody SuscripcionPeticion peticion) {
        SuscripcionDto s = suscripciones.suscribir(UsuarioActual.de(jwt, familiaId), peticion.recompensaId());
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/suscripciones/" + s.id())).body(s);
    }

    @GetMapping
    public List<SuscripcionDto> listarSuscripciones(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) @Pattern(regexp = "ACTIVA|PAUSADA|CANCELADA") String estado,
            @RequestParam(required = false) Long hijoId) {
        return suscripciones.listar(UsuarioActual.de(jwt, familiaId), estado, hijoId);
    }

    @PutMapping("/{suscripcionId}/estado")
    public SuscripcionDto cambiarEstadoSuscripcion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long suscripcionId, @Valid @RequestBody EstadoSuscripcionPeticion peticion) {
        return suscripciones.cambiarEstado(UsuarioActual.de(jwt, familiaId), suscripcionId, peticion.estado());
    }
}
