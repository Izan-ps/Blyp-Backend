package com.blyp.service;

import com.blyp.application.port.in.GastosUseCase;
import com.blyp.model.Ticket;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemTicketRepository;
import com.blyp.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Gastos del periodo: total, comparación con el periodo anterior, por categoría,
 * por tienda y últimos tickets. Los datos salen de los tickets leídos con IA.
 */
@Service
public class GastosService implements GastosUseCase {

    private final Propietarios propietarios;
    private final TicketRepository tickets;
    private final ItemTicketRepository items;

    public GastosService(Propietarios propietarios, TicketRepository tickets, ItemTicketRepository items) {
        this.propietarios = propietarios;
        this.tickets = tickets;
        this.items = items;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getGastos(String email, String periodo) {
        Usuario usuario = propietarios.usuario(email);
        boolean anual = "año".equals(periodo) || "anio".equals(periodo);
        LocalDate hasta = LocalDate.now();
        LocalDate desde = anual ? hasta.withDayOfYear(1) : hasta.withDayOfMonth(1);
        LocalDate desdeAnterior = anual ? desde.minusYears(1) : desde.minusMonths(1);
        LocalDate hastaAnterior = anual ? hasta.minusYears(1) : hasta.minusMonths(1);

        BigDecimal total = items.totalGastos(usuario.getId(), desde, hasta);
        BigDecimal anterior = items.totalGastos(usuario.getId(), desdeAnterior, hastaAnterior);

        List<Map<String, Object>> categorias = items.gastosPorCategoria(usuario.getId(), desde, hasta).stream()
                .limit(8)
                .map(r -> fila("categoria", r[0] != null ? r[0] : "Otros", r[1]))
                .toList();

        List<Map<String, Object>> tiendas = items.gastosPorTienda(usuario.getId(), desde, hasta).stream()
                .limit(6)
                .map(r -> fila("tienda", r[0] != null ? r[0] : "Sin tienda", r[1]))
                .toList();

        List<Map<String, Object>> ultimos = new ArrayList<>();
        for (Ticket t : tickets.findTop10ByUsuarioIdAndFechaBetweenOrderByFechaDesc(usuario.getId(), desde, hasta)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("fecha", t.getFecha());
            m.put("tienda", t.getTienda());
            m.put("total", items.calcularTotalTicket(t.getId()));
            ultimos.add(m);
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("periodo", anual ? "año" : "mes");
        r.put("desde", desde);
        r.put("hasta", hasta);
        r.put("total", total);
        r.put("anterior", anterior);
        r.put("numTickets", tickets.countByUsuarioIdAndFechaBetween(usuario.getId(), desde, hasta));
        r.put("categorias", categorias);
        r.put("tiendas", tiendas);
        r.put("tickets", ultimos);
        return r;
    }

    private static Map<String, Object> fila(String clave, Object nombre, Object total) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(clave, nombre);
        m.put("total", total);
        return m;
    }
}
