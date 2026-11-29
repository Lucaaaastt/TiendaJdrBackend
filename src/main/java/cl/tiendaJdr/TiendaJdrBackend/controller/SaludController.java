package cl.tiendaJdr.TiendaJdrBackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Salud", description = "Estado de la aplicacion")
@RestController
public class SaludController {

    @Operation(
        summary = "Consultar el estado de la API",
        responses = {
            @ApiResponse(responseCode = "200", description = "La API responde")
        }
    )
    @GetMapping("/api/health")
    public Map<String, String> salud() {
        return Map.of("estado", "ok");
    }
}
