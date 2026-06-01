package com.blyp.controller;

import com.blyp.application.port.in.TelegramUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Telegram", description = "Bot de Telegram: webhook de mensajes y vinculación de cuentas (solo plan Pro)")
@RestController
@RequestMapping("/api/telegram")
public class TelegramController {

    private final TelegramUseCase telegramService;

    public TelegramController(TelegramUseCase telegramService) {
        this.telegramService = telegramService;
    }

    @SecurityRequirements
    @Operation(summary = "Webhook de Telegram", description = "Recibe actualizaciones de Telegram (mensajes de texto y audio). Endpoint público; Telegram envía los updates aquí.")
    @ApiResponse(responseCode = "200", description = "Update procesado")
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody Map<String, Object> update) {
        telegramService.procesarUpdate(update);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Generar código de vinculación", description = "Devuelve un código de 6 caracteres válido 15 minutos para vincular la cuenta de Blyp con Telegram")
    @ApiResponse(responseCode = "200", description = "Código de vinculación y estado de vinculación actual")
    @PostMapping("/vincular")
    public ResponseEntity<Map<String, Object>> vincular(@AuthenticationPrincipal UserDetails user) {
        String codigo   = telegramService.generarCodigoVinculacion(user.getUsername());
        boolean vinculado = telegramService.tieneCuentaVinculada(user.getUsername());
        return ResponseEntity.ok(Map.of("codigo", codigo, "vinculado", vinculado));
    }

    @Operation(summary = "Comprobar estado de vinculación con Telegram")
    @ApiResponse(responseCode = "200", description = "true si la cuenta está vinculada con Telegram")
    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> estado(@AuthenticationPrincipal UserDetails user) {
        boolean vinculado = telegramService.tieneCuentaVinculada(user.getUsername());
        return ResponseEntity.ok(Map.of("vinculado", vinculado));
    }

    @Operation(summary = "Desvincular cuenta de Telegram")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Cuenta desvinculada")
    })
    @DeleteMapping("/vincular")
    public ResponseEntity<Void> desvincular(@AuthenticationPrincipal UserDetails user) {
        telegramService.desvincular(user.getUsername());
        return ResponseEntity.noContent().build();
    }
}
