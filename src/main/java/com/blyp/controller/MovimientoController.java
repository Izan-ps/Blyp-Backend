package com.blyp.controller;

import com.blyp.application.port.in.MovimientoUseCase;
import com.blyp.dto.MovimientoDto;
import com.blyp.dto.ResumenDto;
import com.blyp.model.Movimiento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Movimientos", description = "Historial de entradas y salidas")
@RestController
@RequestMapping("/api/movimientos")
public class MovimientoController {

    private final MovimientoUseCase movimientos;

    public MovimientoController(MovimientoUseCase movimientos) {
        this.movimientos = movimientos;
    }

    @Operation(summary = "Historial", description = "Movimientos de los últimos `dias` días (máx. 366), opcionalmente filtrados por tipo.")
    @GetMapping
    public List<MovimientoDto> listar(@AuthenticationPrincipal UserDetails user,
                                      @RequestParam(defaultValue = "30") int dias,
                                      @RequestParam(required = false) Movimiento.Tipo tipo) {
        return movimientos.listar(user.getUsername(), dias, tipo);
    }

    @Operation(summary = "Resumen", description = "Totales de la despensa y actividad de la última semana.")
    @GetMapping("/resumen")
    public ResumenDto resumen(@AuthenticationPrincipal UserDetails user) {
        return movimientos.resumen(user.getUsername());
    }
}
