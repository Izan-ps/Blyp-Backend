package com.blyp.controller;

import com.blyp.dto.MensajeDto;
import com.blyp.application.port.in.MensajeUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Mensajes", description = "Avisos y notificaciones generados por el sistema (p.ej. stock bajo)")
@RestController
@RequestMapping("/api/mensajes")
public class MensajeController {

    private final MensajeUseCase mensajeService;

    public MensajeController(MensajeUseCase mensajeService) {
        this.mensajeService = mensajeService;
    }

    @Operation(summary = "Listar mensajes del usuario", description = "Devuelve todos los mensajes ordenados por fecha descendente")
    @ApiResponse(responseCode = "200", description = "Lista de mensajes")
    @GetMapping
    public ResponseEntity<List<MensajeDto>> listar(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(mensajeService.listar(user.getUsername()));
    }

    @Operation(summary = "Eliminar mensaje")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Mensaje eliminado"),
        @ApiResponse(responseCode = "404", description = "Mensaje no encontrado o no pertenece al usuario")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable UUID id) {
        mensajeService.eliminar(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }
}
