package cl.tiendaJdr.TiendaJdrBackend.controller;

import cl.tiendaJdr.TiendaJdrBackend.dto.ProductoDTO;
import cl.tiendaJdr.TiendaJdrBackend.dto.ProductoSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.service.ProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Tag(name = "Productos", description = "Gestion del catalogo")
@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
@Slf4j
public class ProductoController {

    private final ProductoService productoService;

    @Operation(
        summary = "Listar productos activos",
        responses = {
            @ApiResponse(responseCode = "200", description = "Catalogo disponible")
        }
    )
    @GetMapping
    public List<ProductoDTO> listarProductos() {
        List<ProductoDTO> productos = productoService.listarProductos();
        log.info("Se a realizado el listado de productos correctamente");
        return productos;
    }

    @Operation(
        summary = "Consultar un producto",
        responses = {
            @ApiResponse(responseCode = "200", description = "Producto encontrado"),
            @ApiResponse(responseCode = "400", description = "ID de producto invalido"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
        }
    )
    @GetMapping("/{id}")
    public ProductoDTO buscarProducto(@PathVariable("id") Long id) {
        validarId(id);
        ProductoDTO producto = productoService.buscarProducto(id);
        log.info("Se a realizado la búsqueda del producto {} correctamente", id);
        return producto;
    }

    @Operation(
        summary = "Crear un producto",
        responses = {
            @ApiResponse(responseCode = "201", description = "Producto creado"),
            @ApiResponse(responseCode = "400", description = "Datos del producto invalidos")
        }
    )
    @SecurityRequirement(name = "jwt")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoDTO crearProducto(@Valid @RequestBody ProductoSolicitud datos) {
        ProductoDTO producto = productoService.crearProducto(datos);
        log.info("Se a realizado la creación del producto {} correctamente", producto.id());
        return producto;
    }

    @Operation(
        summary = "Actualizar un producto",
        responses = {
            @ApiResponse(responseCode = "200", description = "Producto actualizado"),
            @ApiResponse(responseCode = "400", description = "ID o datos invalidos"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
        }
    )
    @SecurityRequirement(name = "jwt")
    @PutMapping("/{id}")
    public ProductoDTO actualizarProducto(
        @PathVariable("id") Long id,
        @Valid @RequestBody ProductoSolicitud datos
    ) {
        validarId(id);
        ProductoDTO producto = productoService.actualizarProducto(id, datos);
        log.info("Se a realizado la actualización del producto {} correctamente", id);
        return producto;
    }

    @Operation(
        summary = "Desactivar un producto",
        description = "Quita el producto del catalogo y conserva su registro.",
        responses = {
            @ApiResponse(responseCode = "204", description = "Producto desactivado", content = @Content),
            @ApiResponse(responseCode = "400", description = "ID de producto invalido"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
        }
    )
    @SecurityRequirement(name = "jwt")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarProducto(@PathVariable("id") Long id) {
        validarId(id);
        productoService.eliminarProducto(id);
        log.info("Se a realizado la eliminación del producto {} correctamente", id);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail productoNoEncontrado(NoSuchElementException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    }

    private void validarId(Long id) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El ID debe ser mayor que cero");
        }
    }
}
