package com.blyp.controller;

import com.blyp.config.PlanesConfig;
import com.blyp.dto.GuardarTicketRequest;
import com.blyp.dto.TicketAnalisisRequest;
import com.blyp.model.Usuario;
import com.blyp.repository.TicketRepository;
import com.blyp.repository.UsuarioRepository;
import com.blyp.service.GastosService;
import com.blyp.service.TicketAnalisisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "Tickets y gastos", description = "Análisis de tickets con IA, guardado de compras y consulta de gastos por período")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketAnalisisService ticketAnalisisService;
    private final GastosService gastosService;
    private final TicketRepository ticketRepository;
    private final UsuarioRepository usuarioRepository;
    private final PlanesConfig planesConfig;

    public TicketController(TicketAnalisisService ticketAnalisisService,
                            GastosService gastosService,
                            TicketRepository ticketRepository,
                            UsuarioRepository usuarioRepository,
                            PlanesConfig planesConfig) {
        this.ticketAnalisisService = ticketAnalisisService;
        this.gastosService         = gastosService;
        this.ticketRepository      = ticketRepository;
        this.usuarioRepository     = usuarioRepository;
        this.planesConfig          = planesConfig;
    }

    @Operation(summary = "Analizar ticket con IA", description = "Extrae productos, precios y tienda de una imagen o PDF usando Groq. Sujeto al límite mensual del plan (3 normal / 7 pro)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Análisis completado con lista de items y tienda"),
        @ApiResponse(responseCode = "400", description = "Imagen demasiado grande o formato inválido"),
        @ApiResponse(responseCode = "429", description = "Límite mensual de lecturas de ticket alcanzado")
    })
    @PostMapping("/analizar")
    public ResponseEntity<Map<String, Object>> analizar(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody TicketAnalisisRequest request) {

        String imagenBase64 = request.getImagenBase64();
        if (imagenBase64.length() > 10_000_000) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "La imagen es demasiado grande (máximo ~7 MB)"));
        }

        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        LocalDate desde = LocalDate.now().withDayOfMonth(1);
        LocalDate hasta = LocalDate.now();
        long usados = ticketRepository.countByUsuarioIdAndFechaBetween(usuario.getId(), desde, hasta);
        int limite  = planesConfig.getLimiteTickets(usuario.getRole().name());

        if (usados >= limite) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "Has alcanzado el límite de " + limite + " lecturas de ticket este mes."));
        }

        return ResponseEntity.ok(ticketAnalisisService.analizarTicket(request.getImagenBase64()));
    }

    @Operation(summary = "Guardar ticket analizado", description = "Persiste el ticket con sus items y calcula el total")
    @ApiResponse(responseCode = "200", description = "Ticket guardado con id, total y fecha")
    @PostMapping
    public ResponseEntity<Map<String, Object>> guardar(
            @AuthenticationPrincipal UserDetails user,
            @RequestBody GuardarTicketRequest request) {
        return ResponseEntity.ok(gastosService.guardarTicket(user.getUsername(), request));
    }

    @Operation(summary = "Consultar gastos por período", description = "Devuelve total gastado, top 10 categorías y últimos 10 tickets del período indicado")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Resumen de gastos con categorías y tickets recientes")
    })
    @GetMapping("/gastos")
    public ResponseEntity<Map<String, Object>> gastos(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(defaultValue = "mes") String periodo) {
        return ResponseEntity.ok(gastosService.getGastos(user.getUsername(), periodo));
    }
}
