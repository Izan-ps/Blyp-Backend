package com.blyp.controller;

import com.blyp.service.PagosService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/pagos")
public class PagosController {

    private final PagosService pagosService;

    public PagosController(PagosService pagosService) {
        this.pagosService = pagosService;
    }

    @PostMapping("/crear-sesion")
    public ResponseEntity<Map<String, String>> crearSesion(@AuthenticationPrincipal UserDetails user) throws Exception {
        String url = pagosService.crearSesion(user.getUsername());
        return ResponseEntity.ok(Map.of("url", url));
    }

    @PostMapping("/cancelar")
    public ResponseEntity<Void> cancelar(@AuthenticationPrincipal UserDetails user) throws Exception {
        pagosService.cancelarSuscripcion(user.getUsername());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        pagosService.procesarWebhook(payload, sigHeader);
        return ResponseEntity.ok().build();
    }
}
