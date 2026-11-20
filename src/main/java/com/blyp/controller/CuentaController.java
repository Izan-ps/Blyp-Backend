package com.blyp.controller;

import com.blyp.dto.CambiarPasswordRequest;
import com.blyp.dto.PerfilDto;
import com.blyp.application.port.in.CuentaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Cuenta", description = "Perfil, contraseña, 2FA y eliminación de cuenta")
@RestController
@RequestMapping("/api/cuenta")
public class CuentaController {

    private final CuentaUseCase cuentaService;

    public CuentaController(CuentaUseCase cuentaService) {
        this.cuentaService = cuentaService;
    }

    @Operation(summary = "Obtener perfil del usuario autenticado")
    @ApiResponse(responseCode = "200", description = "Datos del perfil")
    @GetMapping("/perfil")
    public ResponseEntity<PerfilDto> getPerfil(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(cuentaService.getPerfil(user.getUsername()));
    }

    @Operation(summary = "Solicitar código para cambiar contraseña", description = "Envía un código de 6 dígitos al email del usuario")
    @ApiResponse(responseCode = "200", description = "Código enviado al email")
    @PostMapping("/solicitar-cambio-password")
    public ResponseEntity<Map<String, String>> solicitarCambio(@AuthenticationPrincipal UserDetails user) {
        cuentaService.solicitarCambioPassword(user.getUsername());
        return ResponseEntity.ok(Map.of("mensaje", "Código enviado a tu correo"));
    }

    @Operation(summary = "Cambiar contraseña con código de verificación")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Contraseña actualizada"),
        @ApiResponse(responseCode = "400", description = "Código incorrecto o expirado")
    })
    @PostMapping("/cambiar-password")
    public ResponseEntity<Map<String, String>> cambiarPassword(
            @AuthenticationPrincipal UserDetails user,
            @RequestBody CambiarPasswordRequest request) {
        cuentaService.cambiarPassword(user.getUsername(), request.codigo(), request.nuevaPassword());
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada"));
    }

    @Operation(summary = "Cambiar la foto de perfil", description = "Recibe {foto: data URL JPG/PNG/WebP, máx. ~150 KB}")
    @ApiResponse(responseCode = "204", description = "Foto guardada")
    @PutMapping("/foto")
    public ResponseEntity<Void> cambiarFoto(@AuthenticationPrincipal UserDetails user, @RequestBody Map<String, String> body) {
        String foto = body.get("foto");
        if (foto == null || foto.isBlank()) return ResponseEntity.badRequest().build();
        cuentaService.cambiarFoto(user.getUsername(), foto);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Quitar la foto de perfil")
    @ApiResponse(responseCode = "204", description = "Foto quitada")
    @DeleteMapping("/foto")
    public ResponseEntity<Void> quitarFoto(@AuthenticationPrincipal UserDetails user) {
        cuentaService.cambiarFoto(user.getUsername(), null);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Activar o desactivar 2FA", description = "Alterna el estado del segundo factor de autenticación")
    @ApiResponse(responseCode = "200", description = "Estado actual de 2FA tras el cambio")
    @PostMapping("/toggle-2fa")
    public ResponseEntity<Map<String, Object>> toggle2fa(@AuthenticationPrincipal UserDetails user) {
        boolean activo = cuentaService.toggle2fa(user.getUsername());
        return ResponseEntity.ok(Map.of("has2fa", activo));
    }

    @Operation(summary = "Eliminar cuenta", description = "Borra permanentemente el usuario y todos sus datos")
    @ApiResponse(responseCode = "204", description = "Cuenta eliminada")
    @DeleteMapping
    public ResponseEntity<Void> eliminarCuenta(@AuthenticationPrincipal UserDetails user) {
        cuentaService.eliminarCuenta(user.getUsername());
        return ResponseEntity.noContent().build();
    }
}
