package es.upm.tfg.prestamos;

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

/** Préstamos entre hermanos (etiqueta Cuentas). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/prestamos")
@Tag(name = "Cuentas")
public class ControladorPrestamos {

    private final ServicioPrestamos prestamos;

    public ControladorPrestamos(ServicioPrestamos prestamos) {
        this.prestamos = prestamos;
    }

    @PostMapping
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("PRESTAMOS")
    public ResponseEntity<PrestamoDto> pedirPrestamo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody PrestamoPeticion peticion) {
        PrestamoDto p = prestamos.pedir(UsuarioActual.de(jwt, familiaId), peticion);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/prestamos/" + p.id())).body(p);
    }

    @GetMapping
    public List<PrestamoDto> listarPrestamos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false)
            @Pattern(regexp = "PROPUESTO|ACEPTADO|ACTIVO|VENCIDO|DEVUELTO|RECHAZADO|CANCELADO") String estado) {
        return prestamos.listar(UsuarioActual.de(jwt, familiaId), estado);
    }

    @PutMapping("/{prestamoId}/estado")
    public PrestamoDto cambiarEstadoPrestamo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long prestamoId, @Valid @RequestBody EstadoPrestamoPeticion peticion) {
        return prestamos.cambiarEstado(UsuarioActual.de(jwt, familiaId), prestamoId, peticion.estado());
    }
}
