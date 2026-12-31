package es.upm.tfg.plantillas;

import java.math.BigDecimal;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.seguridad.UsuarioActual;
import es.upm.tfg.tareas.PlantillaTareaDto;
import es.upm.tfg.tienda.PlantillaRecompensaDto;
import es.upm.tfg.tienda.TipoRecompensa;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * «Mis plantillas» de la familia (V28): {@code /familias/{familiaId}/plantillas-tarea} y
 * {@code .../plantillas-recompensa}. Solo los adultos, que son los que crean tareas y premios.
 */
@RestController
@RequestMapping("/api/v1/familias/{familiaId}")
@Tag(name = "Plantillas")
@PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
public class ControladorPlantillas {

    private final ServicioPlantillas plantillas;

    public ControladorPlantillas(ServicioPlantillas plantillas) {
        this.plantillas = plantillas;
    }

    public record PlantillaTareaPeticion(@NotBlank @Size(max = 80) String titulo, @Size(max = 30) String grupo,
            @NotNull @Positive Long recompensaSugerida, @Size(max = 40) String icono) {
    }

    public record PlantillaRecompensaPeticion(@NotBlank @Size(max = 80) String nombre, @NotNull TipoRecompensa tipo,
            @NotNull @Positive Long categoriaId, @Positive Long precioSugerido,
            @DecimalMin(value = "0.01") BigDecimal precioEuros, @Size(max = 40) String icono) {
    }

    public record CambiosPlantillaPeticion(@Size(min = 1, max = 80) String nombre, @Positive Long precio,
            @DecimalMin(value = "0.01") BigDecimal precioEuros) {
    }

    @GetMapping("/plantillas-tarea")
    public List<PlantillaTareaDto> listarPlantillasTarea(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return plantillas.tareas(UsuarioActual.de(jwt, familiaId));
    }

    @PostMapping("/plantillas-tarea")
    public ResponseEntity<PlantillaTareaDto> crearPlantillaTarea(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId, @Valid @RequestBody PlantillaTareaPeticion p) {
        PlantillaTareaDto t = plantillas.crearTarea(UsuarioActual.de(jwt, familiaId),
                new ServicioPlantillas.NuevaPlantillaTarea(p.titulo(), p.grupo(), p.recompensaSugerida(), p.icono()));
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/plantillas-tarea/" + t.id())).body(t);
    }

    @PatchMapping("/plantillas-tarea/{plantillaId}")
    public PlantillaTareaDto editarPlantillaTarea(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long plantillaId, @Valid @RequestBody CambiosPlantillaPeticion c) {
        return plantillas.editarTarea(UsuarioActual.de(jwt, familiaId), plantillaId, cambios(c));
    }

    @DeleteMapping("/plantillas-tarea/{plantillaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarPlantillaTarea(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long plantillaId) {
        plantillas.quitarTarea(UsuarioActual.de(jwt, familiaId), plantillaId);
    }

    @GetMapping("/plantillas-recompensa")
    public List<PlantillaRecompensaDto> listarPlantillasRecompensa(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId) {
        return plantillas.recompensas(UsuarioActual.de(jwt, familiaId));
    }

    @PostMapping("/plantillas-recompensa")
    public ResponseEntity<PlantillaRecompensaDto> crearPlantillaRecompensa(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId, @Valid @RequestBody PlantillaRecompensaPeticion p) {
        PlantillaRecompensaDto r = plantillas.crearRecompensa(UsuarioActual.de(jwt, familiaId),
                new ServicioPlantillas.NuevaPlantillaRecompensa(p.nombre(), p.tipo(), p.categoriaId(), p.precioSugerido(),
                        p.precioEuros(), p.icono()));
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/plantillas-recompensa/" + r.id()))
                .body(r);
    }

    @PatchMapping("/plantillas-recompensa/{plantillaId}")
    public PlantillaRecompensaDto editarPlantillaRecompensa(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long familiaId, @PathVariable long plantillaId, @Valid @RequestBody CambiosPlantillaPeticion c) {
        return plantillas.editarRecompensa(UsuarioActual.de(jwt, familiaId), plantillaId, cambios(c));
    }

    @DeleteMapping("/plantillas-recompensa/{plantillaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarPlantillaRecompensa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long plantillaId) {
        plantillas.quitarRecompensa(UsuarioActual.de(jwt, familiaId), plantillaId);
    }

    private static ServicioPlantillas.CambiosPlantilla cambios(CambiosPlantillaPeticion c) {
        return new ServicioPlantillas.CambiosPlantilla(c.nombre(), c.precio(), c.precioEuros());
    }
}
