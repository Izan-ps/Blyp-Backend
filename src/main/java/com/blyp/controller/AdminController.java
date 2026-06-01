package com.blyp.controller;

import com.blyp.model.Role;
import com.blyp.model.Usuario;
import com.blyp.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Admin", description = "Panel de administración — solo ROLE_ADMIN")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UsuarioRepository usuarioRepository;

    public AdminController(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/usuarios")
    public ResponseEntity<List<Map<String, Object>>> listarUsuarios() {
        List<Map<String, Object>> usuarios = usuarioRepository.findAll().stream()
                .map(u -> Map.<String, Object>of(
                        "id",          u.getId(),
                        "nombre",      u.getNombre(),
                        "email",       u.getEmail(),
                        "role",        u.getRole().name(),
                        "verificado",  u.isVerificado(),
                        "has2fa",      u.isHas2fa(),
                        "createdAt",   u.getCreatedAt() != null ? u.getCreatedAt().toString() : ""
                ))
                .toList();
        return ResponseEntity.ok(usuarios);
    }

    @PatchMapping("/usuarios/{id}/role")
    public ResponseEntity<Void> cambiarRole(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        try {
            usuario.setRole(Role.valueOf(body.get("role")));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol inválido");
        }
        usuarioRepository.save(usuario);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/usuarios/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        usuarioRepository.delete(usuario);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        List<Usuario> todos = usuarioRepository.findAll();
        long total    = todos.size();
        long pro      = todos.stream().filter(u -> u.getRole() == Role.ROLE_PRO).count();
        long admin    = todos.stream().filter(u -> u.getRole() == Role.ROLE_ADMIN).count();
        long verified = todos.stream().filter(Usuario::isVerificado).count();
        LocalDateTime hace7dias = LocalDateTime.now().minusDays(7);
        long nuevos7d = todos.stream().filter(u -> u.getCreatedAt() != null && u.getCreatedAt().isAfter(hace7dias)).count();
        return ResponseEntity.ok(Map.of(
                "total", total,
                "pro", pro,
                "admin", admin,
                "verificados", verified,
                "nuevosUltimos7dias", nuevos7d
        ));
    }
}
