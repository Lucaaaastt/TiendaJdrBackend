package cl.tiendaJdr.TiendaJdrBackend.service;

import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioDTO;
import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.dto.InicioSesionSolicitud;
import cl.tiendaJdr.TiendaJdrBackend.model.Usuario;
import cl.tiendaJdr.TiendaJdrBackend.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private static final String PREFIJO_HASH = "{bcrypt-sha256}";
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public Optional<UsuarioDTO> iniciarSesion(InicioSesionSolicitud datos) {
        return usuarioRepository.findByCorreoIgnoreCase(datos.correo())
            .filter(usuario -> verificarContrasena(usuario, datos.contrasena()))
            .map(this::aDto);
    }

    public List<UsuarioDTO> listarUsuarios() {
        return usuarioRepository.findAll().stream().map(this::aDto).toList();
    }

    public UsuarioDTO buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
            .map(this::aDto)
            .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado: " + id));
    }

    public UsuarioDTO crearUsuario(UsuarioSolicitud datos) {
        Usuario usuario = new Usuario();
        copiarDatos(usuario, datos);
        return aDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioDTO actualizarUsuario(Long id, UsuarioSolicitud datos) {
        Usuario usuario = usuarioRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado: " + id));
        copiarDatos(usuario, datos);
        return aDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public boolean eliminarUsuario(Long id) {
        Usuario usuario = usuarioRepository.buscarParaEliminar(id)
            .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado: " + id));
        if (usuarioRepository.tieneVentas(id)) {
            return false;
        }
        usuarioRepository.delete(usuario);
        return true;
    }

    private void copiarDatos(Usuario usuario, UsuarioSolicitud datos) {
        var existente = usuarioRepository.findByCorreoIgnoreCase(datos.correo());
        if (existente.isPresent() && !existente.get().getId().equals(usuario.getId())) {
            throw new IllegalArgumentException("El correo ya está registrado");
        }
        usuario.setNombre(datos.nombre());
        usuario.setCorreo(datos.correo());
        usuario.setContrasena(codificarContrasena(datos.contrasena()));
    }

    private boolean verificarContrasena(Usuario usuario, String contrasena) {
        String guardada = usuario.getContrasena();
        if (guardada.startsWith(PREFIJO_HASH)) {
            return encoder.matches(prepararContrasena(contrasena), guardada.substring(PREFIJO_HASH.length()));
        }
        if (!contrasena.equals(guardada)) {
            return false;
        }

        // La actualización condicional evita sobrescribir un cambio concurrente de contraseña.
        return usuarioRepository.migrarContrasena(usuario.getId(), guardada, codificarContrasena(contrasena)) == 1;
    }

    private String codificarContrasena(String contrasena) {
        return PREFIJO_HASH + encoder.encode(prepararContrasena(contrasena));
    }

    private String prepararContrasena(String contrasena) {
        // SHA-256 en Base64 evita truncar contraseñas al límite de 72 bytes de BCrypt.
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(contrasena.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible", e);
        }
    }

    private UsuarioDTO aDto(Usuario usuario) {
        return new UsuarioDTO(usuario.getId(), usuario.getNombre(), usuario.getCorreo(), usuario.getRol());
    }
}
