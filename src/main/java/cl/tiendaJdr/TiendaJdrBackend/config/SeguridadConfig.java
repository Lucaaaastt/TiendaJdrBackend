package cl.tiendaJdr.TiendaJdrBackend.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.util.Base64;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SeguridadConfig {

    public static final String EMISOR = "tienda-jdr";
    public static final String AUDIENCIA = "tienda-jdr-api";

    @Bean
    SecretKey claveJwt(@Value("${JWT_SECRET_BASE64}") String secreto) {
        byte[] clave = Base64.getDecoder().decode(secreto);
        if (clave.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET_BASE64 requiere al menos 32 bytes aleatorios");
        }
        return new SecretKeySpec(clave, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey clave) {
        return NimbusJwtEncoder.withSecretKey(clave).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey clave) {
        var decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(EMISOR),
            new JwtAudienceValidator(AUDIENCIA),
            new JwtClaimValidator<>("exp", Objects::nonNull),
            new JwtClaimValidator<String>("sub", SeguridadConfig::esIdValido)));
        return decoder;
    }

    private static boolean esIdValido(String sujeto) {
        try {
            return Long.parseLong(sujeto) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("rol");
        roles.setAuthorityPrefix("ROLE_");
        var autenticacion = new JwtAuthenticationConverter();
        autenticacion.setJwtGrantedAuthoritiesConverter(roles);

        return http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(rutas -> rutas
                .requestMatchers(HttpMethod.GET, "/api/health", "/api/productos", "/api/productos/*").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/api/health", "/api/productos", "/api/productos/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/usuarios", "/api/usuarios/login").permitAll()
                .requestMatchers("/api/productos", "/api/productos/**", "/api/usuarios", "/api/usuarios/**")
                    .hasRole("ADMIN")
                .requestMatchers("/api/ventas", "/api/ventas/**").hasAnyRole("CLIENTE", "ADMIN")
                .requestMatchers("/api/**").denyAll()
                .anyRequest().permitAll())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(autenticacion)))
            .build();
    }
}
