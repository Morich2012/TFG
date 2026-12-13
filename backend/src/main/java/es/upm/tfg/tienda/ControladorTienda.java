package es.upm.tfg.tienda;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import es.upm.tfg.cuentas.CantidadPeticion;
import es.upm.tfg.progreso.RequiereMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Tienda familiar: recompensas, compras, canjes por euros y pagos pendientes (etiqueta Tienda). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Tienda")
public class ControladorTienda {

    private final ServicioRecompensas recompensas;
    private final ServicioCompras compras;
    private final ServicioPagos pagos;

    public ControladorTienda(ServicioRecompensas recompensas, ServicioCompras compras, ServicioPagos pagos) {
        this.recompensas = recompensas;
        this.compras = compras;
        this.pagos = pagos;
    }

    @GetMapping("/plantillas-recompensa")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public List<PlantillaRecompensaDto> plantillasRecompensas() {
        return recompensas.plantillas();
    }

    @GetMapping("/familias/{familiaId}/recompensas")
    public List<RecompensaDto> listarRecompensas(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId) {
        return recompensas.listar(UsuarioActual.de(jwt, familiaId));
    }

    @PostMapping("/familias/{familiaId}/recompensas")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public ResponseEntity<RecompensaDto> crearRecompensa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @Valid @RequestBody RecompensaPeticion peticion) {
        RecompensaDto r = recompensas.crear(UsuarioActual.de(jwt, familiaId), peticion);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/recompensas/" + r.id())).body(r);
    }

    @PatchMapping("/familias/{familiaId}/recompensas/{recompensaId}")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public RecompensaDto editarRecompensa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long recompensaId, @Valid @RequestBody RecompensaCambios cambios) {
        return recompensas.editar(UsuarioActual.de(jwt, familiaId), recompensaId, cambios);
    }

    @DeleteMapping("/familias/{familiaId}/recompensas/{recompensaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public void archivarRecompensa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long recompensaId) {
        recompensas.archivar(UsuarioActual.de(jwt, familiaId), recompensaId);
    }

    @GetMapping("/familias/{familiaId}/recompensas/{recompensaId}/precios")
    public List<PrecioHistoricoDto> historialPrecios(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long recompensaId) {
        return recompensas.precios(UsuarioActual.de(jwt, familiaId), recompensaId);
    }

    @PostMapping("/familias/{familiaId}/compras")
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("TIENDA")
    public ResponseEntity<CompraDto> comprarRecompensa(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody CompraPeticion peticion) {
        CompraDto c = compras.comprar(UsuarioActual.de(jwt, familiaId), peticion, clave);
        return ResponseEntity.created(URI.create("/api/v1/familias/" + familiaId + "/compras/" + c.id())).body(c);
    }

    @GetMapping("/familias/{familiaId}/compras")
    public List<CompraDto> listarCompras(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(required = false) EstadoCompra estado, @RequestParam(required = false) Long hijoId) {
        return compras.listar(UsuarioActual.de(jwt, familiaId), estado, hijoId);
    }

    @PutMapping("/familias/{familiaId}/compras/{compraId}/entrega")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public CompraDto entregarCompra(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long compraId) {
        return compras.entregar(UsuarioActual.de(jwt, familiaId), compraId);
    }

    @PutMapping("/familias/{familiaId}/compras/{compraId}/cancelacion")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public CompraDto cancelarCompra(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long compraId) {
        return compras.cancelar(UsuarioActual.de(jwt, familiaId), compraId);
    }

    @PostMapping("/familias/{familiaId}/canjes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('HIJO')")
    @RequiereMecanica("TIENDA")
    public PagoPendienteDto canjearEuros(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestHeader(name = "Idempotency-Key", required = false) @Size(max = 64) String clave,
            @Valid @RequestBody CantidadPeticion peticion) {
        return pagos.canjear(UsuarioActual.de(jwt, familiaId), peticion.cantidad(), clave);
    }

    @GetMapping("/familias/{familiaId}/pagos-pendientes")
    public List<PagoPendienteDto> listarPagosPendientes(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @RequestParam(defaultValue = "PENDIENTE") @Pattern(regexp = "PENDIENTE|PAGADO") String estado) {
        return pagos.listar(UsuarioActual.de(jwt, familiaId), estado);
    }

    @PutMapping("/familias/{familiaId}/pagos-pendientes/{pagoId}/pago")
    @PreAuthorize("hasAnyRole('ADULTO_ADMIN', 'ADULTO')")
    public PagoPendienteDto marcarPagado(@AuthenticationPrincipal Jwt jwt, @PathVariable long familiaId,
            @PathVariable long pagoId) {
        return pagos.marcarPagado(UsuarioActual.de(jwt, familiaId), pagoId);
    }
}
