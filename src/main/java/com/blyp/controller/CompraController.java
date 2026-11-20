package com.blyp.controller;

import com.blyp.application.port.in.CompraUseCase;
import com.blyp.dto.FinalizarCompraRequest;
import com.blyp.dto.ItemCompraDto;
import com.blyp.dto.ItemCompraRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.blyp.service.Propietarios;
import com.blyp.tiemporeal.EventosCompra;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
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
    private final Propietarios propietarios;
    private final EventosCompra eventos;

    public CompraController(CompraUseCase compra, Propietarios propietarios, EventosCompra eventos) {
        this.compra = compra;
        this.propietarios = propietarios;
        this.eventos = eventos;
    }

    @Operation(summary = "Avisos en directo de la lista (SSE)",
            description = "Llega un evento «compra» cada vez que alguien de la casa cambia la lista o la despensa. No lleva datos: hay que volver a pedir la lista.")
    @GetMapping(value = "/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter eventos(@AuthenticationPrincipal UserDetails user, HttpServletResponse res) {
        res.setHeader("Cache-Control", "no-cache");
        res.setHeader("X-Accel-Buffering", "no"); // que ningún proxy retenga los avisos
        return eventos.suscribir(propietarios.usuario(user.getUsername()).getId());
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
