package com.blyp.controller;

import com.blyp.service.TelegramService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/telegram")
public class TelegramController {

    private final TelegramService telegramService;

    public TelegramController(TelegramService telegramService) {
        this.telegramService = telegramService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody Map<String, Object> update) {
        telegramService.procesarUpdate(update);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/vincular")
    public ResponseEntity<Map<String, Object>> vincular(@AuthenticationPrincipal UserDetails user) {
        String codigo   = telegramService.generarCodigoVinculacion(user.getUsername());
        boolean vinculado = telegramService.tieneCuentaVinculada(user.getUsername());
        return ResponseEntity.ok(Map.of("codigo", codigo, "vinculado", vinculado));
    }

    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> estado(@AuthenticationPrincipal UserDetails user) {
        boolean vinculado = telegramService.tieneCuentaVinculada(user.getUsername());
        return ResponseEntity.ok(Map.of("vinculado", vinculado));
    }

    @DeleteMapping("/vincular")
    public ResponseEntity<Void> desvincular(@AuthenticationPrincipal UserDetails user) {
        telegramService.desvincular(user.getUsername());
        return ResponseEntity.noContent().build();
    }
}
