package com.blyp.controller;

import com.blyp.application.port.in.PagosUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Pagos", description = "Suscripción Pro vía Stripe: inicio de sesión de pago, cancelación y webhook de eventos")
@RestController
@RequestMapping("/api/pagos")
public class PagosController {

    private final PagosUseCase pagosService;

    public PagosController(PagosUseCase pagosService) {
        this.pagosService = pagosService;
    }

    @Operation(summary = "Crear sesión de pago Stripe", description = "Genera una URL de Stripe Checkout para activar el plan Pro")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "URL de Stripe Checkout"),
        @ApiResponse(responseCode = "503", description = "Stripe no está configurado")
    })
    @PostMapping("/crear-sesion")
    public ResponseEntity<Map<String, String>> crearSesion(@AuthenticationPrincipal UserDetails user) throws Exception {
        String url = pagosService.crearSesion(user.getUsername());
        return ResponseEntity.ok(Map.of("url", url));
    }

    @Operation(summary = "Cancelar suscripción activa", description = "Cancela la suscripción en Stripe y revierte el rol a ROLE_USER")
    @ApiResponse(responseCode = "200", description = "Suscripción cancelada")
    @PostMapping("/cancelar")
    public ResponseEntity<Void> cancelar(@AuthenticationPrincipal UserDetails user) throws Exception {
        pagosService.cancelarSuscripcion(user.getUsername());
        return ResponseEntity.ok().build();
    }

    @SecurityRequirements
    @Operation(summary = "Webhook de Stripe", description = "Endpoint público que recibe eventos de Stripe (checkout.session.completed, customer.subscription.deleted). No requiere autenticación; la integridad se valida con la firma HMAC.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Evento procesado"),
        @ApiResponse(responseCode = "400", description = "Firma del webhook inválida")
    })
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        pagosService.procesarWebhook(payload, sigHeader);
        return ResponseEntity.ok().build();
    }
}
