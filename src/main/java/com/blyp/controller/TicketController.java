package com.blyp.controller;

import com.blyp.application.port.in.TicketUseCase;
import com.blyp.config.PlanesConfig;
import com.blyp.dto.TicketAnalisisRequest;
import com.blyp.model.Usuario;
import com.blyp.repository.TicketRepository;
import com.blyp.service.Propietarios;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "Tickets", description = "Lectura de tickets de compra con IA para dar entrada a los alimentos")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketUseCase analisis;
    private final TicketRepository tickets;
    private final Propietarios propietarios;
    private final PlanesConfig planes;

    public TicketController(TicketUseCase analisis, TicketRepository tickets, Propietarios propietarios,
                            PlanesConfig planes) {
        this.analisis = analisis;
        this.tickets = tickets;
        this.propietarios = propietarios;
        this.planes = planes;
    }

    @Operation(summary = "Leer ticket", description = "Extrae alimentos, cantidades y precios de una foto o PDF. No guarda nada: la entrada se confirma con POST /api/despensa/entradas (origen TICKET).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Productos detectados"),
            @ApiResponse(responseCode = "429", description = "Límite mensual alcanzado")
    })
    @PostMapping("/analizar")
    public Map<String, Object> analizar(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody TicketAnalisisRequest request) {
        if (request.getImagenBase64().length() > 10_000_000) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen es demasiado grande (máximo ~7 MB)");
        }
        Usuario usuario = propietarios.usuario(user.getUsername());
        LocalDate hoy = LocalDate.now();
        long usados = tickets.countByUsuarioIdAndFechaBetween(usuario.getId(), hoy.withDayOfMonth(1), hoy);
        int limiteMes = planes.getLimiteTickets(usuario.getRole().name());
        if (usados >= limiteMes) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Has llegado al máximo de " + limiteMes + " tickets este mes.");
        }
        return analisis.analizarTicket(request.getImagenBase64());
    }

    @Operation(summary = "Tickets usados este mes")
    @GetMapping("/uso")
    public Map<String, Object> uso(@AuthenticationPrincipal UserDetails user) {
        Usuario usuario = propietarios.usuario(user.getUsername());
        LocalDate hoy = LocalDate.now();
        long usados = tickets.countByUsuarioIdAndFechaBetween(usuario.getId(), hoy.withDayOfMonth(1), hoy);
        return Map.of("usados", usados, "limite", planes.getLimiteTickets(usuario.getRole().name()), "pro", usuario.isPro());
    }
}
