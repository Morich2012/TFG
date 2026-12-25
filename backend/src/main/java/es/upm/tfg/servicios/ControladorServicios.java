package es.upm.tfg.servicios;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

/** Servicios que ofrecen los hijos y sus contratos (etiqueta Tareas). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}")
@Tag(name = "Tareas")
public class ControladorServicios {

    private final ServicioEmprendimiento servicios;

    public ControladorServicios(ServicioEmprendimiento servicios) {
        this.servicios = servicios;
    }

    @PostMapping("/servicios")
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("SERVICIOS")
    public ResponseEntity<ServicioDto> ofrecerServicio(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody ServicioPeticion peticion) {
        ServicioDto s = servicios.crear(UsuarioActual.de(jwt, familiaId), peticion);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/servicios/" + s.id())).body(s);
    }

    @GetMapping("/servicios")
    public List<ServicioDto> listarServicios(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) Long hijoId) {
        return servicios.listar(UsuarioActual.de(jwt, familiaId), hijoId);
    }

    @DeleteMapping("/servicios/{servicioId}")
    @PreAuthorize("hasRole('HIJO')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirarServicio(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long servicioId) {
        servicios.retirar(UsuarioActual.de(jwt, familiaId), servicioId);
    }

    @PostMapping("/servicios/{servicioId}/contratos")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ResponseEntity<ContratoDto> contratarServicio(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long servicioId) {
        ContratoDto c = servicios.contratar(UsuarioActual.de(jwt, familiaId), servicioId);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/contratos/" + c.id())).body(c);
    }

    @GetMapping("/contratos")
    public List<ContratoDto> listarContratos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) @Pattern(regexp = "CONTRATADO|HECHO|PAGADO|CANCELADO") String estado,
            @RequestParam(required = false) Long hijoId) {
        return servicios.listarContratos(UsuarioActual.de(jwt, familiaId), estado, hijoId);
    }

    @PutMapping("/contratos/{contratoId}/estado")
    public ContratoDto cambiarEstadoContrato(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long contratoId, @Valid @RequestBody EstadoContratoPeticion peticion) {
        return servicios.cambiarEstado(UsuarioActual.de(jwt, familiaId), contratoId, peticion.estado());
    }
}
