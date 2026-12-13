package es.upm.tfg.reglas;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Paga periódica de un hijo: {@code /familias/{familiaId}/miembros/{miembroId}/paga} (RF-11). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/miembros/{miembroId}/paga")
@Tag(name = "Reglas")
public class ControladorPaga {

    private final ServicioPagas pagas;

    public ControladorPaga(ServicioPagas pagas) {
        this.pagas = pagas;
    }

    @GetMapping
    public ReglaPagaDto obtenerPaga(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId) {
        return pagas.obtener(UsuarioActual.de(jwt, familiaId), miembroId);
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ReglaPagaDto configurarPaga(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @Valid @RequestBody ReglaPagaDto regla) {
        return pagas.configurar(UsuarioActual.de(jwt, familiaId), miembroId, regla);
    }

    @DeleteMapping
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarPaga(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId) {
        pagas.quitar(UsuarioActual.de(jwt, familiaId), miembroId);
    }
}
