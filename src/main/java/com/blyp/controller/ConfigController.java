package com.blyp.controller;

import com.blyp.config.PlanesConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Configuración", description = "Parámetros públicos de la aplicación consumidos por el frontend")
@RestController
@RequestMapping("/api/config")
public class ConfigController {

    private final PlanesConfig planesConfig;

    public ConfigController(PlanesConfig planesConfig) {
        this.planesConfig = planesConfig;
    }

    @SecurityRequirements
    @Operation(summary = "Límites de planes", description = "Devuelve los límites de tickets al mes y fotos de la despensa al año por plan. Endpoint público, no requiere autenticación.")
    @ApiResponse(responseCode = "200", description = "Límites actuales de los planes Normal y Pro")
    @GetMapping("/planes")
    public ResponseEntity<Map<String, Object>> planes() {
        return ResponseEntity.ok(Map.of(
            "user", Map.of("ticketsMes", planesConfig.getUser().getTicketsMes(),
                          "fotosAnio", planesConfig.getUser().getFotosAnio()),
            "pro",  Map.of("ticketsMes", planesConfig.getPro().getTicketsMes(),
                          "fotosAnio", planesConfig.getPro().getFotosAnio(),
                          "precio", planesConfig.getPro().getPrecio())
        ));
    }
}
