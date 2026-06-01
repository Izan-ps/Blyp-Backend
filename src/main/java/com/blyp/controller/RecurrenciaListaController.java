package com.blyp.controller;

import com.blyp.dto.RecurrenciaListaDto;
import com.blyp.application.port.in.RecurrenciaListaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Recurrencias", description = "Productos que se añaden automáticamente a la lista automática cada X días")
@RestController
@RequestMapping("/api/listas/recurrencias")
public class RecurrenciaListaController {

    private final RecurrenciaListaUseCase service;

    public RecurrenciaListaController(RecurrenciaListaUseCase service) {
        this.service = service;
    }

    @Operation(summary = "Listar recurrencias del usuario")
    @GetMapping
    public ResponseEntity<List<RecurrenciaListaDto>> listar(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(service.listar(user.getUsername()));
    }

    @Operation(summary = "Crear recurrencia")
    @PostMapping
    public ResponseEntity<RecurrenciaListaDto> crear(
            @AuthenticationPrincipal UserDetails user,
            @RequestBody Map<String, Object> body) {
        String nombre  = (String) body.get("nombre");
        int cantidad   = body.get("cantidad") instanceof Number n ? n.intValue() : 1;
        int cadaDias   = body.get("cadaDias") instanceof Number n ? n.intValue() : 7;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.crear(user.getUsername(), nombre, cantidad, cadaDias));
    }

    @Operation(summary = "Editar recurrencia")
    @PutMapping("/{id}")
    public ResponseEntity<RecurrenciaListaDto> editar(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body) {
        String nombre = (String) body.get("nombre");
        int cantidad  = body.get("cantidad") instanceof Number n ? n.intValue() : 1;
        int cadaDias  = body.get("cadaDias") instanceof Number n ? n.intValue() : 7;
        return ResponseEntity.ok(service.editar(user.getUsername(), id, nombre, cantidad, cadaDias));
    }

    @Operation(summary = "Eliminar recurrencia")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable UUID id) {
        service.eliminar(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }
}
