package es.upm.tfg.felicitaciones;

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

/** Felicitaciones de los adultos a un hijo: {@code /familias/{familiaId}/...felicitaciones}. */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}")
@Tag(name = "Felicitaciones")
public class ControladorFelicitaciones {

    private final ServicioFelicitaciones felicitaciones;

    public ControladorFelicitaciones(ServicioFelicitaciones felicitaciones) {
        this.felicitaciones = felicitaciones;
    }

    @PostMapping("/miembros/{miembroId}/felicitaciones")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ResponseEntity<FelicitacionDto> felicitar(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @Valid @RequestBody NuevaFelicitacionDto felicitacion) {
        FelicitacionDto f = felicitaciones.felicitar(UsuarioActual.de(jwt, familiaId), miembroId, felicitacion.texto(),
                felicitacion.motivo());
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/felicitaciones/" + f.id()))
                .body(f);
    }

    @GetMapping("/miembros/{miembroId}/felicitaciones")
    public List<FelicitacionDto> listarFelicitaciones(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @RequestParam(defaultValue = "false") boolean sinLeer) {
        return felicitaciones.listar(UsuarioActual.de(jwt, familiaId), miembroId, sinLeer);
    }

    @PutMapping("/felicitaciones/{felicitacionId}/lectura")
    @PreAuthorize("hasRole('HIJO')")
    public FelicitacionDto leerFelicitacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long felicitacionId) {
        return felicitaciones.leer(UsuarioActual.de(jwt, familiaId), felicitacionId);
    }
}
