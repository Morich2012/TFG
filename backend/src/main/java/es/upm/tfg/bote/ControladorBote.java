package es.upm.tfg.bote;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** El bote común de la familia (etiqueta Cuentas). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/bote")
@Tag(name = "Cuentas")
public class ControladorBote {

    private final ServicioBote bote;

    public ControladorBote(ServicioBote bote) {
        this.bote = bote;
    }

    @GetMapping
    @RequiereMecanica("ESTADO_FAMILIAR")
    public BoteDto obtenerBote(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return bote.obtener(UsuarioActual.de(jwt, familiaId));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public BoteDto configurarBote(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody BotePeticion peticion) {
        return bote.configurar(UsuarioActual.de(jwt, familiaId), peticion);
    }

    @PostMapping("/gastos")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public BoteDto gastarBote(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody GastoBotePeticion peticion) {
        return bote.gastar(UsuarioActual.de(jwt, familiaId), peticion, clave);
    }
}
