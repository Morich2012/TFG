package es.upm.tfg.estadisticas;

import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Estadísticas de un hijo: {@code /familias/{familiaId}/miembros/{miembroId}/estadisticas} (RF-26). */
@RestController
@Tag(name = "Estadísticas")
public class ControladorEstadisticas {

    private final ServicioEstadisticas estadisticas;

    public ControladorEstadisticas(ServicioEstadisticas estadisticas) {
        this.estadisticas = estadisticas;
    }

    @GetMapping("/api/v1/familias/{familiaId}/miembros/{miembroId}/estadisticas")
    public EstadisticasDto estadisticasMiembro(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "SEMANA") Agrupacion agrupacion) {
        return estadisticas.obtener(UsuarioActual.de(jwt, familiaId), miembroId, desde, hasta, agrupacion);
    }
}
