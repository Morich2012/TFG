package es.upm.tfg.avisos;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Avisos para las notificaciones locales (etiqueta Familia). */
@RestController
@Tag(name = "Familia")
public class ControladorAvisos {

    private final ServicioAvisos avisos;

    public ControladorAvisos(ServicioAvisos avisos) {
        this.avisos = avisos;
    }

    @GetMapping("/api/v1/familias/{familiaId}/avisos")
    public List<AvisoDto> listarAvisos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde) {
        return avisos.listar(UsuarioActual.de(jwt, familiaId), desde);
    }
}
