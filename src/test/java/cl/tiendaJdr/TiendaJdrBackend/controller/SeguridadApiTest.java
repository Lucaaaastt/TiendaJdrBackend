package cl.tiendaJdr.TiendaJdrBackend.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cl.tiendaJdr.TiendaJdrBackend.config.CorsConfig;
import cl.tiendaJdr.TiendaJdrBackend.config.SeguridadConfig;
import cl.tiendaJdr.TiendaJdrBackend.dto.UsuarioDTO;
import cl.tiendaJdr.TiendaJdrBackend.dto.VentaDTO;
import cl.tiendaJdr.TiendaJdrBackend.model.Usuario.Rol;
import cl.tiendaJdr.TiendaJdrBackend.service.ProductoService;
import cl.tiendaJdr.TiendaJdrBackend.service.SesionJwtService;
import cl.tiendaJdr.TiendaJdrBackend.service.VentaService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
    controllers = {SaludController.class, ProductoController.class, VentaController.class},
    properties = "JWT_SECRET_BASE64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
)
@Import({CorsConfig.class, SeguridadConfig.class, SesionJwtService.class})
class SeguridadApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private SesionJwtService sesiones;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private ProductoService productos;
    @MockitoBean private VentaService ventas;

    @Test
    void permiteConsultarSaludSinTokenYExigeTokenParaVentas() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
        mvc.perform(head("/api/health")).andExpect(status().isOk());
        mvc.perform(get("/api/ventas")).andExpect(status().isUnauthorized());
    }

    @Test
    void permiteElPreflightDelFrontendParaUnaSolicitudAutenticada() throws Exception {
        mvc.perform(options("/api/ventas")
            .header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void rechazaUnTokenVencido() throws Exception {
        var claims = JwtClaimsSet.builder()
            .issuer(SeguridadConfig.EMISOR)
            .audience(List.of(SeguridadConfig.AUDIENCIA))
            .subject("2")
            .claim("rol", "CLIENTE")
            .expiresAt(Instant.now().minusSeconds(300))
            .build();
        String vencido = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
        mvc.perform(get("/api/ventas").header("Authorization", "Bearer " + vencido))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void elClienteSoloPuedeLeerSusComprasYNoPuedeEditarProductos() throws Exception {
        when(ventas.buscarVenta(10L)).thenReturn(new VentaDTO(10L, 3L, null, 0L, List.of()));
        String cliente = bearer(Rol.CLIENTE);
        mvc.perform(get("/api/ventas").header("Authorization", cliente)).andExpect(status().isOk());
        verify(ventas).listarVentasDeUsuario(2L);
        mvc.perform(get("/api/ventas").param("usuarioId", "3").header("Authorization", cliente))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/ventas/10/detalles").header("Authorization", cliente))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/ventas").header("Authorization", cliente)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"usuarioId":3,"detalles":[{"productoId":1,"cantidad":1}]}
                """))
            .andExpect(status().isForbidden());
        verify(ventas, never()).crearVenta(any());
        mvc.perform(put("/api/productos/1").header("Authorization", cliente))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/ventas/10").header("Authorization", bearer(Rol.ADMIN)))
            .andExpect(status().isOk());
    }

    private String bearer(Rol rol) {
        return "Bearer " + sesiones.crearSesion(new UsuarioDTO(2L, "Prueba", "prueba@ejemplo.test", rol)).accessToken();
    }
}
