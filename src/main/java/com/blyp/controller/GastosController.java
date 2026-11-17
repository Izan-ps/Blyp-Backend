package com.blyp.controller;

import com.blyp.application.port.in.GastosUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Gastos (Pro)", description = "Lo gastado en comida según los tickets guardados")
@RestController
@RequestMapping("/api/gastos")
public class GastosController {

    private final GastosUseCase gastos;

    public GastosController(GastosUseCase gastos) {
        this.gastos = gastos;
    }

    @Operation(summary = "Resumen de gastos", description = "periodo = mes | año")
    @GetMapping
    public Map<String, Object> resumen(@AuthenticationPrincipal UserDetails user,
                                       @RequestParam(defaultValue = "mes") String periodo) {
        return gastos.getGastos(user.getUsername(), periodo);
    }
}
