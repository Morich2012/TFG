package es.upm.tfg.aprende;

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

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Vídeos de Aprende, sus preguntas y las recomendaciones (etiqueta Aprende). */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/videos")
@Tag(name = "Aprende")
public class ControladorVideos {

    private final ServicioVideos videos;

    public ControladorVideos(ServicioVideos videos) {
        this.videos = videos;
    }

    @GetMapping
    public List<VideoDto> listarVideos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) Long hijoId) {
        return videos.listar(UsuarioActual.de(jwt, familiaId), hijoId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ResponseEntity<VideoDto> anadirVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody VideoPeticion peticion) {
        VideoDto v = videos.crear(UsuarioActual.de(jwt, familiaId), peticion);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/videos/" + v.id())).body(v);
    }

    @DeleteMapping("/{videoId}")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId, @PathVariable long videoId) {
        videos.borrar(UsuarioActual.de(jwt, familiaId), videoId);
    }

    @PutMapping("/{videoId}/oculto")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public VideoDto ocultarVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long videoId, @Valid @RequestBody OcultoPeticion peticion) {
        return videos.ocultar(UsuarioActual.de(jwt, familiaId), videoId, peticion.oculto());
    }

    @PutMapping("/{videoId}/recomendaciones/{hijoId}")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public VideoDto recomendarVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long videoId, @PathVariable long hijoId) {
        return videos.recomendar(UsuarioActual.de(jwt, familiaId), videoId, hijoId, true);
    }

    @DeleteMapping("/{videoId}/recomendaciones/{hijoId}")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public VideoDto quitarRecomendacion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long videoId, @PathVariable long hijoId) {
        return videos.recomendar(UsuarioActual.de(jwt, familiaId), videoId, hijoId, false);
    }

    @PostMapping("/{videoId}/visualizaciones")
    @PreAuthorize("hasRole('HIJO')")
    public VisualizacionDto verVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long videoId, @Valid @RequestBody VisualizacionPeticion peticion) {
        return videos.ver(UsuarioActual.de(jwt, familiaId), videoId, peticion.respuesta());
    }
}
