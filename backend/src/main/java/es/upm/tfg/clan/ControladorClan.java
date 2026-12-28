package es.upm.tfg.clan;

import java.net.URI;
import java.util.List;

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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** El Clan: muro de la familia ({@code /muro}) y megahucha común ({@code /megahucha}). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}")
@Tag(name = "Clan")
public class ControladorClan {

    private final ServicioMuro muro;
    private final ServicioMegahucha megahucha;

    public ControladorClan(ServicioMuro muro, ServicioMegahucha megahucha) {
        this.muro = muro;
        this.megahucha = megahucha;
    }

    @GetMapping("/muro")
    public List<MensajeMuroDto> listarMuro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return muro.listar(UsuarioActual.de(jwt, familiaId));
    }

    @PostMapping("/muro")
    public ResponseEntity<MensajeMuroDto> escribirMuro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody NuevoMensajeDto mensaje) {
        MensajeMuroDto m = muro.escribir(UsuarioActual.de(jwt, familiaId), mensaje.texto());
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/muro/" + m.id())).body(m);
    }

    @DeleteMapping("/muro/{mensajeId}")
    public ResponseEntity<Void> borrarMensajeMuro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long mensajeId) {
        muro.borrar(UsuarioActual.de(jwt, familiaId), mensajeId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/muro/{mensajeId}/reacciones/{miembroId}")
    public MensajeMuroDto reaccionarMuro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long mensajeId, @PathVariable long miembroId, @Valid @RequestBody ReaccionDto reaccion) {
        return muro.reaccionar(UsuarioActual.de(jwt, familiaId), mensajeId, miembroId, reaccion.emoji());
    }

    @DeleteMapping("/muro/{mensajeId}/reacciones/{miembroId}")
    public MensajeMuroDto quitarReaccionMuro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long mensajeId, @PathVariable long miembroId) {
        return muro.quitarReaccion(UsuarioActual.de(jwt, familiaId), mensajeId, miembroId);
    }

    @GetMapping("/megahucha")
    public MegahuchaDto obtenerMegahucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return megahucha.obtener(UsuarioActual.de(jwt, familiaId));
    }

    @PutMapping("/megahucha")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public MegahuchaDto configurarMegahucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody MegahuchaPeticion peticion) {
        return megahucha.configurar(UsuarioActual.de(jwt, familiaId), peticion);
    }

    @PostMapping("/megahucha/aportaciones")
    @PreAuthorize("hasRole('HIJO')")
    public MegahuchaDto aportarMegahucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody AportacionPeticion peticion) {
        return megahucha.aportar(UsuarioActual.de(jwt, familiaId), peticion.cantidad(), clave);
    }

    @PostMapping("/megahucha/usos")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public MegahuchaDto usarMegahucha(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave) {
        return megahucha.usar(UsuarioActual.de(jwt, familiaId), clave);
    }
}
