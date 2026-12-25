package es.upm.tfg.cuentas;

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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Donaciones desde la hucha solidaria (etiqueta Huchas). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}")
@Tag(name = "Huchas")
public class ControladorDonaciones {

    private final ServicioDonaciones donaciones;

    public ControladorDonaciones(ServicioDonaciones donaciones) {
        this.donaciones = donaciones;
    }

    @PostMapping("/huchas/{huchaId}/donaciones")
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("HUCHA_SOLIDARIA")
    public ResponseEntity<DonacionDto> donarHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody CantidadPeticion peticion) {
        DonacionDto d = donaciones.donar(UsuarioActual.de(jwt, familiaId), huchaId, peticion.cantidad(), clave);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/donaciones/" + d.id())).body(d);
    }

    @GetMapping("/donaciones")
    public List<DonacionDto> listarDonaciones(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(defaultValue = "PENDIENTE") @Pattern(regexp = "PENDIENTE|ENTREGADA") String estado) {
        return donaciones.listar(UsuarioActual.de(jwt, familiaId), estado);
    }

    @PutMapping("/donaciones/{donacionId}/entrega")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public DonacionDto entregarDonacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long donacionId, @Valid @RequestBody EntregaDonacionPeticion peticion) {
        return donaciones.entregar(UsuarioActual.de(jwt, familiaId), donacionId, peticion.aportacionFamiliaCentimos());
    }
}
