package cl.tiendaJdr.TiendaJdrBackend.service;

import static cl.tiendaJdr.TiendaJdrBackend.config.SeguridadConfig.AUDIENCIA;
import static cl.tiendaJdr.TiendaJdrBackend.config.SeguridadConfig.EMISOR;

import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioDTO;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SesionJwtService {

    private final JwtEncoder encoder;

    public Sesion crearSesion(UsuarioDTO usuario) {
        Instant ahora = Instant.now();
        var claims = JwtClaimsSet.builder()
            .issuer(EMISOR)
            .audience(List.of(AUDIENCIA))
            .subject(usuario.id().toString())
            .issuedAt(ahora)
            .expiresAt(ahora.plusSeconds(900))
            .claim("rol", usuario.rol().name())
            .build();
        var jwt = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
        return new Sesion(usuario, jwt.getTokenValue(), 900);
    }

    public record Sesion(@JsonUnwrapped UsuarioDTO usuario, String accessToken, int expiresIn) {}
}
