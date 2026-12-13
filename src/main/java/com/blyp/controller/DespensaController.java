package com.blyp.controller;

import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Despensa", description = "Inventario de alimentos y sus entradas y salidas")
@RestController
@RequestMapping("/api/despensa")
public class DespensaController {

    private final DespensaUseCase despensa;

    public DespensaController(DespensaUseCase despensa) {
        this.despensa = despensa;
    }

    @Operation(summary = "Productos de la despensa, ordenados por nombre")
    @GetMapping
    public List<ProductoDto> listar(@AuthenticationPrincipal UserDetails user) {
        return despensa.listar(user.getUsername());
    }

    @Operation(summary = "Registrar entrada", description = "Suma stock (crea el producto si no existe) y guarda el movimiento. Origen: MANUAL, CODIGO, TICKET o COMPRA. " +
            "Con dictado=true lo guardado viene de un dictado de la despensa y gasta uno del cupo anual (429 si no quedan).")
    @PostMapping("/entradas")
    public List<ProductoDto> entrada(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody EntradaRequest request,
                                     @RequestParam(defaultValue = "false") boolean dictado) {
        return despensa.registrarEntrada(user.getUsername(), request, dictado);
    }

    @Operation(summary = "Registrar salida", description = "Resta stock sin bajar de 0 y guarda el movimiento. El producto se queda en la despensa aunque llegue a 0.")
    @PostMapping("/salidas")
    public List<ProductoDto> salida(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody SalidaRequest request) {
        return despensa.registrarSalida(user.getUsername(), request);
    }

    @Operation(summary = "Editar producto", description = "Nombre, categoría, unidad, mínimo, ideal, compra automática o corregir la cantidad (queda como ajuste).")
    @PatchMapping("/productos/{id}")
    public ProductoDto editar(@AuthenticationPrincipal UserDetails user, @PathVariable UUID id,
                              @Valid @RequestBody EditarProductoRequest request) {
        return despensa.editar(user.getUsername(), id, request);
    }

    @Operation(summary = "Eliminar producto", description = "El historial de movimientos se conserva.")
    @DeleteMapping("/productos/{id}")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal UserDetails user, @PathVariable UUID id) {
        despensa.eliminar(user.getUsername(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Buscar código de barras", description = "Primero en tu despensa; si no, en Open Food Facts.")
    @GetMapping("/codigo/{codigo}")
    public CodigoBarrasDto codigo(@AuthenticationPrincipal UserDetails user, @PathVariable String codigo) {
        return despensa.buscarCodigo(user.getUsername(), codigo);
    }
}
