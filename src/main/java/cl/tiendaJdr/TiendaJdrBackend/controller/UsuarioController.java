package cl.tiendaJdr.TiendaJdrBackend.controller;

import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioDTO;
import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.dto.InicioSesionSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.service.UsuarioService;
import cl.tiendaJdr.TiendaJdrBackend.service.SesionJwtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.sql.SQLException;
import java.util.List;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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

@Tag(name = "Usuarios", description = "Registro, ingreso y gestion de usuarios")
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Slf4j
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final SesionJwtService sesiones;

    @Operation(
        summary = "Verificar las credenciales",
        description = "Devuelve el perfil del usuario si el correo y la clave coinciden.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Credenciales correctas"),
            @ApiResponse(responseCode = "400", description = "Datos de ingreso invalidos"),
            @ApiResponse(responseCode = "401", description = "Correo o clave incorrectos")
        }
    )
    @PostMapping("/login")
    public SesionJwtService.Sesion iniciarSesion(@Valid @RequestBody InicioSesionSolicitud datos) {
        UsuarioDTO usuario = usuarioService.iniciarSesion(datos)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Correo o contraseña incorrectos"));
        log.info("Se ha realizado el inicio de sesión del usuario {} correctamente", usuario.id());
        return sesiones.crearSesion(usuario);
    }

    @Operation(
        summary = "Listar usuarios",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de usuarios")
        }
    )
    @SecurityRequirement(name = "jwt")
    @GetMapping
    public List<UsuarioDTO> listarUsuarios() {
        List<UsuarioDTO> usuarios = usuarioService.listarUsuarios();
        log.info("Se ha realizado el listado de usuarios correctamente");
        return usuarios;
    }

    @Operation(
        summary = "Consultar un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuario encontrado"),
            @ApiResponse(responseCode = "400", description = "ID de usuario invalido"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
        }
    )
    @SecurityRequirement(name = "jwt")
    @GetMapping("/{id}")
    public UsuarioDTO buscarUsuario(@PathVariable("id") Long id) {
        validarId(id);
        UsuarioDTO usuario = usuarioService.buscarUsuario(id);
        log.info("Se ha realizado la búsqueda del usuario {} correctamente", id);
        return usuario;
    }

    @Operation(
        summary = "Registrar un usuario",
        description = "Crea una cuenta con rol CLIENTE.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Usuario registrado"),
            @ApiResponse(responseCode = "400", description = "Datos del usuario invalidos"),
            @ApiResponse(responseCode = "409", description = "Correo ya registrado")
        }
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SesionJwtService.Sesion crearUsuario(@Valid @RequestBody UsuarioSolicitud datos) {
        UsuarioDTO usuario = usuarioService.crearUsuario(datos);
        log.info("Se ha realizado la creación del usuario {} correctamente", usuario.id());
        return sesiones.crearSesion(usuario);
    }

    @Operation(
        summary = "Actualizar un usuario",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuario actualizado"),
            @ApiResponse(responseCode = "400", description = "ID o datos invalidos"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado"),
            @ApiResponse(responseCode = "409", description = "Correo ya registrado")
        }
    )
    @SecurityRequirement(name = "jwt")
    @PutMapping("/{id}")
    public UsuarioDTO actualizarUsuario(
        @PathVariable("id") Long id,
        @Valid @RequestBody UsuarioSolicitud datos
    ) {
        validarId(id);
        UsuarioDTO usuario = usuarioService.actualizarUsuario(id, datos);
        log.info("Se ha realizado la actualización del usuario {} correctamente", id);
        return usuario;
    }

    @Operation(
        summary = "Eliminar un usuario",
        responses = {
            @ApiResponse(responseCode = "204", description = "Usuario eliminado", content = @Content),
            @ApiResponse(responseCode = "400", description = "ID de usuario invalido"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado"),
            @ApiResponse(responseCode = "409", description = "El usuario tiene ventas registradas")
        }
    )
    @SecurityRequirement(name = "jwt")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable("id") Long id) {
        validarId(id);
        if (!usuarioService.eliminarUsuario(id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        log.info("Se ha realizado la eliminación del usuario {} correctamente", id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail usuarioNoEncontrado(NoSuchElementException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail correoDuplicado(IllegalArgumentException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, error.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail solicitudRechazada(ResponseStatusException error) {
        return ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail correoDuplicadoEnBaseDeDatos(DataIntegrityViolationException error) {
        // La restricción única también protege dos solicitudes simultáneas.
        if (error.getMostSpecificCause() instanceof SQLException causa
            && "23505".equals(causa.getSQLState())) {
            return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "El correo ya está registrado");
        }
        throw error;
    }

    private void validarId(Long id) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El ID debe ser mayor que cero");
        }
    }
}
