package com.blyp.controller;

import com.blyp.service.HogarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Casa", description = "Compartir la despensa con quien vive contigo")
@RestController
@RequestMapping("/api/hogar")
public class HogarController {

    private final HogarService hogar;

    public HogarController(HogarService hogar) {
        this.hogar = hogar;
    }

    @Operation(summary = "Estado de mi casa")
    @GetMapping
    public Map<String, Object> estado(@AuthenticationPrincipal UserDetails user) {
        return hogar.estado(user.getUsername());
    }

    @Operation(summary = "Crear o renovar el código para invitar")
    @PostMapping("/invitar")
    public Map<String, String> invitar(@AuthenticationPrincipal UserDetails user) {
        return Map.of("codigo", hogar.invitar(user.getUsername()));
    }

    @Operation(summary = "Unirme a una casa con su código")
    @PostMapping("/unirse")
    public Map<String, Object> unirse(@AuthenticationPrincipal UserDetails user, @RequestBody Map<String, String> body) {
        hogar.unirse(user.getUsername(), body.get("codigo"));
        return hogar.estado(user.getUsername());
    }

    @Operation(summary = "Dejar de compartir la casa")
    @PostMapping("/salir")
    public Map<String, Object> salir(@AuthenticationPrincipal UserDetails user) {
        hogar.salir(user.getUsername());
        return hogar.estado(user.getUsername());
    }

    @Operation(summary = "Sacar a alguien de mi casa")
    @DeleteMapping("/miembros/{id}")
    public Map<String, Object> quitar(@AuthenticationPrincipal UserDetails user, @PathVariable UUID id) {
        hogar.quitar(user.getUsername(), id);
        return hogar.estado(user.getUsername());
    }
}
