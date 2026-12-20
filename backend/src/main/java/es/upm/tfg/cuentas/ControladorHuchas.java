package es.upm.tfg.cuentas;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Huchas del hijo (etiqueta Huchas, RF-18). Una hucha es una cuenta: se consulta con
 * {@code GET /cuentas/{cuentaId}}, que es la URL que va en el Location al crearla.
 */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/huchas")
@Tag(name = "Huchas")
@PreAuthorize("hasRole('HIJO')")
public class ControladorHuchas {

    private final ServicioHuchas huchas;

    public ControladorHuchas(ServicioHuchas huchas) {
        this.huchas = huchas;
    }

    @PostMapping
    @RequiereMecanica("HUCHA_META")
    public ResponseEntity<CuentaDto> crearHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody HuchaPeticion peticion) {
        CuentaDto c = huchas.crear(UsuarioActual.de(jwt, familiaId), peticion);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/cuentas/" + c.id())).body(c);
    }

    @PatchMapping("/{huchaId}")
    public CuentaDto editarHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId, @Valid @RequestBody HuchaCambios cambios) {
        return huchas.editar(UsuarioActual.de(jwt, familiaId), huchaId, cambios);
    }

    @DeleteMapping("/{huchaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cerrarHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId) {
        huchas.cerrar(UsuarioActual.de(jwt, familiaId), huchaId);
    }

    @PostMapping("/{huchaId}/aportaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDto aportarHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody CantidadPeticion peticion) {
        return huchas.aportar(UsuarioActual.de(jwt, familiaId), huchaId, peticion.cantidad(), clave);
    }

    @PutMapping("/{huchaId}/bloqueo")
    @RequiereMecanica("HUCHA_BLOQUEADA")
    public CuentaDto bloquearHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId, @Valid @RequestBody BloqueoPeticion peticion) {
        return huchas.bloquear(UsuarioActual.de(jwt, familiaId), huchaId, peticion.hasta());
    }

    @PostMapping("/{huchaId}/retiradas")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDto retirarHucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long huchaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody RetiradaPeticion peticion) {
        return huchas.retirar(UsuarioActual.de(jwt, familiaId), huchaId, peticion, clave);
    }
}
