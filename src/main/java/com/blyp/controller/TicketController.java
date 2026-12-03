package com.blyp.controller;

import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.application.port.in.TicketUseCase;
import com.blyp.dto.ProductoDto;
import com.blyp.service.CupoFotos;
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
import java.util.HashMap;
import java.util.Map;

@Tag(name = "Tickets", description = "Lectura de tickets de compra con IA para dar entrada a los alimentos")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketUseCase analisis;
    private final TicketRepository tickets;
    private final Propietarios propietarios;
    private final PlanesConfig planes;
    private final CupoFotos cupoFotos;
    private final DespensaUseCase despensa;

    public TicketController(TicketUseCase analisis, TicketRepository tickets, Propietarios propietarios,
                            PlanesConfig planes, CupoFotos cupoFotos, DespensaUseCase despensa) {
        this.analisis = analisis;
        this.tickets = tickets;
        this.propietarios = propietarios;
        this.planes = planes;
        this.cupoFotos = cupoFotos;
        this.despensa = despensa;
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
        var nombres = despensa.listar(user.getUsername()).stream().map(ProductoDto::nombre).toList();
        return analisis.analizarTicket(request.getImagenBase64(), nombres);
    }

    @Operation(summary = "Leer una foto de la despensa",
            description = "Detecta los alimentos de una foto de la nevera, el congelador o un armario. No guarda nada: " +
                    "se confirma con POST /api/despensa/entradas?foto=true, que es lo que gasta una foto del cupo anual.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Alimentos detectados"),
            @ApiResponse(responseCode = "429", description = "Cupo anual de fotos agotado")
    })
    @PostMapping("/analizar-despensa")
    public Map<String, Object> analizarDespensa(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody TicketAnalisisRequest request) {
        if (request.getImagenBase64().length() > 10_000_000) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen es demasiado grande (máximo ~7 MB)");
        }
        cupoFotos.comprobar(propietarios.usuario(user.getUsername()));
        var nombres = despensa.listar(user.getUsername()).stream().map(ProductoDto::nombre).toList();
        return analisis.analizarDespensa(request.getImagenBase64(), nombres);
    }

    @Operation(summary = "Tickets usados este mes y fotos de la despensa usadas en 12 meses")
    @GetMapping("/uso")
    public Map<String, Object> uso(@AuthenticationPrincipal UserDetails user) {
        Usuario usuario = propietarios.usuario(user.getUsername());
        LocalDate hoy = LocalDate.now();
        long usados = tickets.countByUsuarioIdAndFechaBetween(usuario.getId(), hoy.withDayOfMonth(1), hoy);
        CupoFotos.Uso fotos = cupoFotos.uso(usuario);
        Map<String, Object> f = new HashMap<>();
        f.put("usados", fotos.usados());
        f.put("limite", fotos.limite());
        f.put("proxima", fotos.proxima());
        return Map.of("usados", usados, "limite", planes.getLimiteTickets(usuario.getRole().name()), "pro", usuario.isPro(),
                "fotos", f);
    }
}
