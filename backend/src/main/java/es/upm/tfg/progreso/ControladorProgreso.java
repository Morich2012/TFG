package es.upm.tfg.progreso;

import es.upm.tfg.familia.MiembroDto.Apariencia;
import es.upm.tfg.progreso.MecanicaMiembroDto.AjusteMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Progreso de un miembro y sus mecánicas: {@code /familias/{familiaId}/miembros/{miembroId}/progreso},
 * {@code .../eventos-experiencia}, {@code .../mecanicas} y {@code .../etapa} (etiqueta Progreso).
 */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}/miembros/{miembroId}")
@Tag(name = "Progreso")
public class ControladorProgreso {

    private final ServicioProgreso progreso;
    private final ServicioMecanicas mecanicas;
    private final ServicioPersonalizacion personalizacion;

    public ControladorProgreso(ServicioProgreso progreso, ServicioMecanicas mecanicas,
            ServicioPersonalizacion personalizacion) {
        this.personalizacion = personalizacion;
        this.progreso = progreso;
        this.mecanicas = mecanicas;
    }

    /** Cuerpo de {@code PUT .../mecanicas/{codigo}}. */
    public record AjustePeticion(@NotNull AjusteMecanica ajuste) {
    }

    /** Cuerpo de {@code PUT .../etapa}: {@code null} = automática por edad y nivel. */
    public record EtapaPeticion(@Min(1) @Max(5) Integer etapaFijada) {
    }

    @GetMapping("/progreso")
    public ProgresoDto obtenerProgreso(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId) {
        return progreso.obtener(UsuarioActual.de(jwt, familiaId), miembroId);
    }

    @GetMapping("/eventos-experiencia")
    public EventoExperienciaDto.Pagina historialExperiencia(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId, @PathVariable long miembroId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano) {
        return progreso.historial(UsuarioActual.de(jwt, familiaId), miembroId, pagina, tamano);
    }

    @GetMapping("/mecanicas")
    public List<MecanicaMiembroDto> listarMecanicas(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId) {
        return mecanicas.listar(UsuarioActual.de(jwt, familiaId), miembroId);
    }

    @PutMapping("/mecanicas/{codigo}")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public MecanicaMiembroDto ajustarMecanica(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @PathVariable String codigo, @Valid @RequestBody AjustePeticion peticion) {
        return mecanicas.ajustar(UsuarioActual.de(jwt, familiaId), miembroId, codigo, peticion.ajuste());
    }

    @GetMapping("/adornos")
    public List<AdornoDto> listarAdornos(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId) {
        return personalizacion.listar(UsuarioActual.de(jwt, familiaId), miembroId);
    }

    @PutMapping("/apariencia")
    public Apariencia cambiarApariencia(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @Valid @RequestBody Apariencia peticion) {
        return personalizacion.cambiar(UsuarioActual.de(jwt, familiaId), miembroId, peticion);
    }

    /** El hijo ha leído entera una lección de Ardi: la primera vez da experiencia (V27). */
    @PutMapping("/lecciones/{mecanica}")
    @PreAuthorize("hasRole('HIJO')")
    public ProgresoDto.LeccionDto completarLeccion(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @PathVariable String mecanica) {
        return progreso.completarLeccion(UsuarioActual.de(jwt, familiaId), miembroId, mecanica);
    }

    @PutMapping("/etapa")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ProgresoDto fijarEtapa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long miembroId, @Valid @RequestBody EtapaPeticion peticion) {
        return progreso.fijarEtapa(UsuarioActual.de(jwt, familiaId), miembroId, peticion.etapaFijada());
    }
}
