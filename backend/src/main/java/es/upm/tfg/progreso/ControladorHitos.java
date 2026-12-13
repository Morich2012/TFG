package es.upm.tfg.progreso;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Hitos de la familia: {@code /familias/{familiaId}/hitos} (etiqueta Progreso, RF-43). */
@RestController
@Tag(name = "Progreso")
public class ControladorHitos {

    private final ServicioProgreso progreso;

    public ControladorHitos(ServicioProgreso progreso) {
        this.progreso = progreso;
    }

    @GetMapping("/api/v1/familias/{familiaId}/hitos")
    public List<HitoFamiliarDto> hitosFamilia(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return progreso.hitos(UsuarioActual.de(jwt, familiaId));
    }
}
