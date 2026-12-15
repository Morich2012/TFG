package es.upm.tfg.retos;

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

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Retos semanales (RF-24): {@code /familias/{familiaId}/retos}. */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/retos")
@Tag(name = "Retos")
public class ControladorRetos {

    private final ServicioRetos retos;

    public ControladorRetos(ServicioRetos retos) {
        this.retos = retos;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ResponseEntity<RetoDto> proponerReto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody NuevoRetoDto reto) {
        RetoDto r = retos.proponer(UsuarioActual.de(jwt, familiaId), reto);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/retos/" + r.id())).body(r);
    }

    @GetMapping
    public List<RetoDto> listarRetos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) Long hijoId, @RequestParam(required = false) EstadoReto estado) {
        return retos.listar(UsuarioActual.de(jwt, familiaId), hijoId, estado);
    }

    @GetMapping("/{retoId}")
    public RetoDto obtenerReto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long retoId) {
        return retos.obtener(UsuarioActual.de(jwt, familiaId), retoId);
    }

    @PutMapping("/{retoId}/aceptacion")
    @PreAuthorize("hasRole('HIJO')")
    public RetoDto aceptarReto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long retoId) {
        return retos.aceptar(UsuarioActual.de(jwt, familiaId), retoId);
    }

    @PutMapping("/{retoId}/retirada")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public RetoDto retirarReto(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long retoId) {
        return retos.retirar(UsuarioActual.de(jwt, familiaId), retoId);
    }
}
