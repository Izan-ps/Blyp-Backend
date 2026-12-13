package com.blyp.controller;

import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.application.port.in.TicketUseCase;
import com.blyp.dto.ProductoDto;
import com.blyp.service.CupoFotos;
import com.blyp.config.PlanesConfig;
import com.blyp.dto.DictadoRequest;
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

    @Operation(summary = "Dictar lo que hay en casa",
            description = "Recibe una grabación (audioBase64, data URL de audio) o el texto escrito y devuelve {texto, items} con los " +
                    "alimentos y cantidades. No guarda nada: se confirma con POST /api/despensa/entradas?dictado=true, que es lo que gasta " +
                    "un dictado del cupo anual.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Alimentos entendidos"),
            @ApiResponse(responseCode = "400", description = "Ni audio ni texto"),
            @ApiResponse(responseCode = "429", description = "Cupo anual de dictados agotado o IA saturada")
    })
    @PostMapping("/analizar-dictado")
    public Map<String, Object> analizarDictado(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody DictadoRequest request) {
        boolean hayTexto = request.getTexto() != null && !request.getTexto().isBlank();
        boolean hayAudio = request.getAudioBase64() != null && !request.getAudioBase64().isBlank();
        if (!hayTexto && !hayAudio) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Graba o escribe lo que tienes en casa.");
        }
        cupoFotos.comprobar(propietarios.usuario(user.getUsername()));
        var nombres = despensa.listar(user.getUsername()).stream().map(ProductoDto::nombre).toList();
        return analisis.analizarDictado(hayAudio && !hayTexto ? request.getAudioBase64() : null,
                hayTexto ? request.getTexto() : null, nombres);
    }

    @Operation(summary = "Tickets usados este mes y dictados de la despensa usados en 12 meses")
    @GetMapping("/uso")
    public Map<String, Object> uso(@AuthenticationPrincipal UserDetails user) {
        Usuario usuario = propietarios.usuario(user.getUsername());
        LocalDate hoy = LocalDate.now();
        long usados = tickets.countByUsuarioIdAndFechaBetween(usuario.getId(), hoy.withDayOfMonth(1), hoy);
        CupoFotos.Uso dictados = cupoFotos.uso(usuario);
        Map<String, Object> f = new HashMap<>();
        f.put("usados", dictados.usados());
        f.put("limite", dictados.limite());
        f.put("proxima", dictados.proxima());
        return Map.of("usados", usados, "limite", planes.getLimiteTickets(usuario.getRole().name()), "pro", usuario.isPro(),
                "dictados", f);
    }
}
