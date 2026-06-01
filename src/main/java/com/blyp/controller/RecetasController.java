package com.blyp.controller;

import com.blyp.application.port.in.RecetasUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Recetas", description = "Generación de recetas con IA usando los ingredientes de la nevera (solo plan Pro)")
@RestController
@RequestMapping("/api/recetas")
public class RecetasController {

    private final RecetasUseCase recetasService;

    public RecetasController(RecetasUseCase recetasService) {
        this.recetasService = recetasService;
    }

    @Operation(summary = "Generar receta con IA", description = "Usa los ingredientes de la nevera del usuario y el mensaje libre para generar una receta adaptada a lo disponible")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Receta generada con nombre, ingredientes, elaboración y tiempo"),
        @ApiResponse(responseCode = "400", description = "Mensaje vacío o demasiado largo (máx. 300 caracteres)"),
        @ApiResponse(responseCode = "503", description = "Servicio de IA no configurado")
    })
    @PostMapping("/generar")
    public ResponseEntity<Map<String, Object>> generar(
            @AuthenticationPrincipal UserDetails user,
            @RequestBody Map<String, String> body) {
        String mensaje = body.getOrDefault("mensaje", "").trim()
                .replaceAll("[\\p{Cntrl}]", " ")
                .trim();
        if (mensaje.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "El mensaje no puede estar vacío"));
        }
        if (mensaje.length() > 300) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "El mensaje es demasiado largo (máximo 300 caracteres)"));
        }
        Map<String, Object> receta = recetasService.generarReceta(user.getUsername(), mensaje);
        return ResponseEntity.ok(receta);
    }
}
