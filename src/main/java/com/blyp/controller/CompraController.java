package com.blyp.controller;

import com.blyp.application.port.in.CompraUseCase;
import com.blyp.dto.FinalizarCompraRequest;
import com.blyp.dto.ItemCompraDto;
import com.blyp.dto.ItemCompraRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Compra", description = "Lista de la compra: automática (según stock) y manual")
@RestController
@RequestMapping("/api/compra")
public class CompraController {

    private final CompraUseCase compra;

    public CompraController(CompraUseCase compra) {
        this.compra = compra;
    }

    @Operation(summary = "Lista de la compra actual")
    @GetMapping
    public List<ItemCompraDto> obtener(@AuthenticationPrincipal UserDetails user) {
        return compra.obtener(user.getUsername());
    }

    @Operation(summary = "Añadir artículo a mano", description = "Si ya está en la lista, suma la cantidad.")
    @PostMapping("/items")
    public List<ItemCompraDto> anadir(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody ItemCompraRequest request) {
        return compra.anadir(user.getUsername(), request);
    }

    @Operation(summary = "Editar artículo manual")
    @PutMapping("/items/{id}")
    public List<ItemCompraDto> editar(@AuthenticationPrincipal UserDetails user, @PathVariable UUID id,
                                      @Valid @RequestBody ItemCompraRequest request) {
        return compra.editar(user.getUsername(), id, request);
    }

    @Operation(summary = "Quitar artículo manual")
    @DeleteMapping("/items/{id}")
    public List<ItemCompraDto> eliminar(@AuthenticationPrincipal UserDetails user, @PathVariable UUID id) {
        return compra.eliminar(user.getUsername(), id);
    }

    @Operation(summary = "Terminar la compra", description = "Lo marcado como comprado entra en la despensa y sale de la lista.")
    @PostMapping("/finalizar")
    public List<ItemCompraDto> finalizar(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody FinalizarCompraRequest request) {
        return compra.finalizar(user.getUsername(), request);
    }
}
