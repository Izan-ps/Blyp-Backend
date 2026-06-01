package com.blyp.controller;

import com.blyp.dto.*;
import com.blyp.application.port.in.AuthUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Autenticación", description = "Registro, verificación de email y login con 2FA opcional")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthUseCase authService;

    public AuthController(AuthUseCase authService) {
        this.authService = authService;
    }

    @Operation(summary = "Registrar nuevo usuario", description = "Crea la cuenta y envía un código de verificación de 6 dígitos al email indicado")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Usuario creado; verificación pendiente"),
        @ApiResponse(responseCode = "409", description = "El email ya está registrado")
    })
    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Revisa tu correo para verificar tu cuenta"));
    }

    @Operation(summary = "Verificar email con código", description = "Valida el código de 6 dígitos y devuelve el JWT si es correcto")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Email verificado; JWT devuelto"),
        @ApiResponse(responseCode = "400", description = "Código incorrecto o expirado")
    })
    @PostMapping("/verificar")
    public ResponseEntity<AuthResponse> verificar(@RequestBody VerificarRequest request) {
        return ResponseEntity.ok(authService.verificarEmail(request.email(), request.codigo()));
    }

    @Operation(summary = "Reenviar código de verificación")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Nuevo código enviado al email"),
        @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    })
    @PostMapping("/reenviar")
    public ResponseEntity<Map<String, String>> reenviar(@RequestBody ReenviarRequest request) {
        authService.reenviarVerificacion(request.email());
        return ResponseEntity.ok(Map.of("mensaje", "Código reenviado"));
    }

    @Operation(summary = "Iniciar sesión", description = "Devuelve un JWT directamente o, si el usuario tiene 2FA activo, un indicador de verificación pendiente")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "JWT devuelto o {pendiente2fa: true} si hay 2FA"),
        @ApiResponse(responseCode = "401", description = "Credenciales incorrectas"),
        @ApiResponse(responseCode = "403", description = "Cuenta no verificada")
    })
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Verificar código 2FA", description = "Valida el segundo factor y devuelve el JWT")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "JWT devuelto"),
        @ApiResponse(responseCode = "400", description = "Código incorrecto o expirado")
    })
    @PostMapping("/verificar-2fa")
    public ResponseEntity<AuthResponse> verificar2fa(@RequestBody VerificarRequest request) {
        return ResponseEntity.ok(authService.verificar2fa(request.email(), request.codigo()));
    }
}
