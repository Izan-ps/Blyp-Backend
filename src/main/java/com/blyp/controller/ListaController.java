package com.blyp.controller;

import com.blyp.dto.ListaDto;
import com.blyp.dto.ListaRequest;
import com.blyp.service.ListaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Listas", description = "Listas de la compra del usuario: CRUD y lista automática calculada desde el stock de la nevera")
@RestController
@RequestMapping("/api/listas")
public class ListaController {

    private final ListaService listaService;

    public ListaController(ListaService listaService) {
        this.listaService = listaService;
    }

    @Operation(summary = "Listar todas las listas guardadas")
    @ApiResponse(responseCode = "200", description = "Listas ordenadas por fecha de modificación descendente")
    @GetMapping
    public ResponseEntity<List<ListaDto>> listar(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(listaService.listar(user.getUsername()));
    }

    @Operation(summary = "Crear nueva lista de la compra")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Lista creada con sus items"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos")
    })
    @PostMapping
    public ResponseEntity<ListaDto> crear(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody ListaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(listaService.crear(user.getUsername(), request));
    }

    @Operation(summary = "Editar lista existente", description = "Reemplaza el nombre e items completos de la lista")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista actualizada"),
        @ApiResponse(responseCode = "404", description = "Lista no encontrada o no pertenece al usuario")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ListaDto> editar(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable UUID id,
            @Valid @RequestBody ListaRequest request) {
        return ResponseEntity.ok(listaService.editar(user.getUsername(), id, request));
    }

    @Operation(summary = "Eliminar lista")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Lista eliminada"),
        @ApiResponse(responseCode = "404", description = "Lista no encontrada")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable UUID id) {
        listaService.eliminar(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lista automática", description = "Calcula dinámicamente qué productos hay que comprar según el stock mínimo configurado en la nevera")
    @ApiResponse(responseCode = "200", description = "Productos por debajo del stock mínimo con cantidad a comprar")
    @GetMapping("/auto")
    public ResponseEntity<?> listaAuto(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(listaService.listaAuto(user.getUsername()));
    }
}
