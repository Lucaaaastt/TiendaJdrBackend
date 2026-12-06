package cl.tiendaJdr.TiendaJdrBackend.controller;

import cl.tiendaJdr.TiendaJdrBackend.dto.VentaDTO;
import cl.tiendaJdr.TiendaJdrBackend.dto.VentaSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.service.VentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Tag(name = "Ventas", description = "Registro, historial y comprobantes de compras")
@SecurityRequirement(name = "jwt")
@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
@Slf4j
public class VentaController {

    private final VentaService ventaService;

    @Operation(
        summary = "Listar ventas",
        description = "Un cliente solo puede listar sus compras. Un administrador puede listar todas las ventas o filtrar por usuarioId.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de ventas"),
            @ApiResponse(responseCode = "400", description = "ID de usuario invalido")
        }
    )
    @GetMapping
    public List<VentaDTO> listarVentas(
        @RequestParam(name = "usuarioId", required = false) Long usuarioId,
        Authentication autenticacion
    ) {
        if (usuarioId != null) {
            validarId(usuarioId);
            verificarAcceso(autenticacion, usuarioId);
            return ventaService.listarVentasDeUsuario(usuarioId);
        }
        if (!esAdmin(autenticacion)) {
            return ventaService.listarVentasDeUsuario(idAutenticado(autenticacion));
        }
        List<VentaDTO> ventas = ventaService.listarVentas();
        log.info("Se ha realizado el listado de ventas correctamente");
        return ventas;
    }

    @Operation(
        summary = "Consultar el comprobante de una compra",
        description = "Devuelve los importes guardados en la compra y el nombre e imagen actuales de cada producto.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Comprobante encontrado"),
            @ApiResponse(responseCode = "400", description = "ID de venta invalido"),
            @ApiResponse(responseCode = "404", description = "Venta no encontrada")
        }
    )
    @GetMapping("/{id}")
    public VentaDTO buscarVenta(@PathVariable("id") Long id, Authentication autenticacion) {
        validarId(id);
        VentaDTO venta = buscarVentaAutorizada(id, autenticacion);
        log.info("Se ha realizado la búsqueda de la venta {} correctamente", id);
        return venta;
    }

    @Operation(
        summary = "Listar las lineas de una venta",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de lineas"),
            @ApiResponse(responseCode = "400", description = "ID de venta invalido"),
            @ApiResponse(responseCode = "404", description = "Venta no encontrada")
        }
    )
    @GetMapping("/{id}/detalles")
    public List<VentaDTO.Detalle> listarDetalles(@PathVariable("id") Long id, Authentication autenticacion) {
        validarId(id);
        return buscarVentaAutorizada(id, autenticacion).detalles();
    }

    @Operation(
        summary = "Consultar una linea de venta",
        responses = {
            @ApiResponse(responseCode = "200", description = "Linea encontrada"),
            @ApiResponse(responseCode = "400", description = "ID de venta o detalle invalido"),
            @ApiResponse(responseCode = "404", description = "Venta o detalle no encontrado")
        }
    )
    @GetMapping("/{id}/detalles/{detalleId}")
    public VentaDTO.Detalle buscarDetalle(
        @PathVariable("id") Long id,
        @PathVariable("detalleId") Long detalleId,
        Authentication autenticacion
    ) {
        validarId(id);
        validarId(detalleId);
        return buscarVentaAutorizada(id, autenticacion).detalles().stream()
            .filter(detalle -> detalle.id().equals(detalleId))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Detalle no encontrado en la venta: " + detalleId));
    }

    @Operation(
        summary = "Registrar una compra",
        description = "Calcula el total con los precios del catalogo y guarda el precio unitario de cada producto.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Compra registrada"),
            @ApiResponse(responseCode = "400", description = "Datos invalidos o importe fuera del limite"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado o producto no disponible")
        }
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VentaDTO crearVenta(@Valid @RequestBody VentaSolicitud datos, Authentication autenticacion) {
        Long usuarioId = idAutenticado(autenticacion);
        if (datos.usuarioId() != null && !usuarioId.equals(datos.usuarioId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puedes registrar una compra para otro usuario");
        }
        VentaDTO venta = ventaService.crearVenta(new VentaSolicitud(usuarioId, datos.detalles()));
        log.info("Se ha realizado el registro de la venta {} correctamente", venta.id());
        return venta;
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail ventaNoEncontrada(NoSuchElementException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    }

    @ExceptionHandler(ArithmeticException.class)
    public ProblemDetail importeFueraDeLimite(ArithmeticException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "El importe de la venta supera el límite permitido");
    }

    private VentaDTO buscarVentaAutorizada(Long id, Authentication autenticacion) {
        VentaDTO venta = ventaService.buscarVenta(id);
        verificarAcceso(autenticacion, venta.usuarioId());
        return venta;
    }

    private void verificarAcceso(Authentication autenticacion, Long propietario) {
        if (!esAdmin(autenticacion) && !idAutenticado(autenticacion).equals(propietario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a estas compras");
        }
    }

    private boolean esAdmin(Authentication autenticacion) {
        return autenticacion.getAuthorities().stream().anyMatch(rol -> rol.getAuthority().equals("ROLE_ADMIN"));
    }

    private Long idAutenticado(Authentication autenticacion) {
        return Long.valueOf(autenticacion.getName());
    }

    private void validarId(Long id) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El ID debe ser mayor que cero");
        }
    }
}
