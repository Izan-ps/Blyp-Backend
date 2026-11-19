package com.blyp.controller;

import com.blyp.application.port.in.CompraUseCase;
import com.blyp.application.port.in.CuentaUseCase;
import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.application.port.in.MovimientoUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Descarga de todos los datos del usuario en JSON (derecho de acceso y portabilidad, arts. 15 y 20 RGPD). */
@Tag(name = "Cuenta", description = "Perfil, contraseña, 2FA y eliminación de cuenta")
@RestController
public class DatosController {

    private final CuentaUseCase cuenta;
    private final DespensaUseCase despensa;
    private final CompraUseCase compra;
    private final MovimientoUseCase movimientos;

    public DatosController(CuentaUseCase cuenta, DespensaUseCase despensa, CompraUseCase compra, MovimientoUseCase movimientos) {
        this.cuenta = cuenta;
        this.despensa = despensa;
        this.compra = compra;
        this.movimientos = movimientos;
    }

    @Operation(summary = "Descargar mis datos", description = "Perfil, despensa, lista de la compra y movimientos del último año, en JSON")
    @GetMapping("/api/cuenta/datos")
    public ResponseEntity<Map<String, Object>> descargar(@AuthenticationPrincipal UserDetails user) {
        String email = user.getUsername();
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("generado", LocalDateTime.now().withNano(0).toString());
        datos.put("perfil", cuenta.getPerfil(email));
        datos.put("despensa", despensa.listar(email));
        datos.put("listaDeLaCompra", compra.obtener(email));
        datos.put("movimientosUltimoAno", movimientos.listar(email, 366, null));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"blyp-mis-datos-" + LocalDate.now() + ".json\"")
                .body(datos);
    }
}
