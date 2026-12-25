package es.upm.tfg.tienda;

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

/** Lista de deseos con espera (etiqueta Tienda). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/deseos")
@Tag(name = "Tienda")
public class ControladorDeseos {

    private final ServicioDeseos deseos;

    public ControladorDeseos(ServicioDeseos deseos) {
        this.deseos = deseos;
    }

    @PostMapping
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("LISTA_DESEOS")
    public ResponseEntity<DeseoDto> apuntarDeseo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody DeseoPeticion peticion) {
        DeseoDto d = deseos.apuntar(UsuarioActual.de(jwt, familiaId), peticion.recompensaId());
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/deseos/" + d.id())).body(d);
    }

    @GetMapping
    public List<DeseoDto> listarDeseos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(defaultValue = "ESPERANDO") @Pattern(regexp = "ESPERANDO|COMPRADO|DESCARTADO") String estado,
            @RequestParam(required = false) Long hijoId) {
        return deseos.listar(UsuarioActual.de(jwt, familiaId), estado, hijoId);
    }

    @DeleteMapping("/{deseoId}")
    @PreAuthorize("hasRole('HIJO')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void descartarDeseo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long deseoId) {
        deseos.descartar(UsuarioActual.de(jwt, familiaId), deseoId);
    }
}
