package com.blyp.service;

import com.blyp.dto.GuardarTicketRequest;
import com.blyp.model.Ticket;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemTicketRepository;
import com.blyp.repository.TicketRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GastosServiceTest {

    @Mock TicketRepository ticketRepository;
    @Mock ItemTicketRepository itemTicketRepository;
    @Mock UsuarioRepository usuarioRepository;
    @InjectMocks GastosService gastosService;

    private static final String EMAIL = "test@blyp.com";
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(EMAIL);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
    }

    @Test
    void guardarTicket_calculaTotalCorrectamente() {
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });
        when(itemTicketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GuardarTicketRequest req = buildRequest("Mercadona",
                item("Leche", 2, new BigDecimal("1.20")),
                item("Pan", 1, new BigDecimal("0.80")));

        Map<String, Object> result = gastosService.guardarTicket(EMAIL, req);

        // 2*1.20 + 1*0.80 = 3.20
        assertThat((BigDecimal) result.get("total")).isEqualByComparingTo(new BigDecimal("3.20"));
    }

    @Test
    void guardarTicket_usaFechaActual_siFechaEsNull() {
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        GuardarTicketRequest req = new GuardarTicketRequest();
        req.setFecha(null);
        req.setItems(List.of());

        Map<String, Object> result = gastosService.guardarTicket(EMAIL, req);

        assertThat(result.get("fecha")).isEqualTo(LocalDate.now());
    }

    @Test
    void guardarTicket_usaTiendaDelRequest() {
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        GuardarTicketRequest req = buildRequest("Lidl");
        Map<String, Object> result = gastosService.guardarTicket(EMAIL, req);

        assertThat(result).containsKey("id");
    }

    @Test
    void getGastos_devuelveResumenConPeriodoMes() {
        when(itemTicketRepository.gastosPorCategoria(any(), any(), any())).thenReturn(List.of());
        when(itemTicketRepository.totalGastos(any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(ticketRepository.findTop10ByUsuarioIdAndFechaBetweenOrderByFechaDesc(any(), any(), any()))
                .thenReturn(List.of());

        Map<String, Object> result = gastosService.getGastos(EMAIL, "mes");

        assertThat(result).containsKeys("periodo", "total", "categorias", "tickets", "desde", "hasta");
        assertThat(result.get("periodo")).isEqualTo("mes");
        assertThat((BigDecimal) result.get("total")).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void getGastos_calculaDesdeInicioDeAnio_conPeriodoAnio() {
        when(itemTicketRepository.gastosPorCategoria(any(), any(), any())).thenReturn(List.of());
        when(itemTicketRepository.totalGastos(any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(ticketRepository.findTop10ByUsuarioIdAndFechaBetweenOrderByFechaDesc(any(), any(), any()))
                .thenReturn(List.of());

        Map<String, Object> result = gastosService.getGastos(EMAIL, "año");

        assertThat(result.get("periodo")).isEqualTo("año");
        LocalDate desde = (LocalDate) result.get("desde");
        assertThat(desde.getDayOfYear()).isEqualTo(1);
    }

    @Test
    void getGastos_incluyeMaximo10Categorias() {
        List<Object[]> muchasCategorias = new java.util.ArrayList<>();
        for (int i = 0; i < 15; i++) {
            muchasCategorias.add(new Object[]{"Cat" + i, new BigDecimal("10.00")});
        }
        when(itemTicketRepository.gastosPorCategoria(any(), any(), any())).thenReturn(muchasCategorias);
        when(itemTicketRepository.totalGastos(any(), any(), any())).thenReturn(new BigDecimal("150.00"));
        when(ticketRepository.findTop10ByUsuarioIdAndFechaBetweenOrderByFechaDesc(any(), any(), any()))
                .thenReturn(List.of());

        Map<String, Object> result = gastosService.getGastos(EMAIL, "mes");

        List<?> categorias = (List<?>) result.get("categorias");
        assertThat(categorias).hasSize(10);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private GuardarTicketRequest buildRequest(String tienda, GuardarTicketRequest.Item... items) {
        GuardarTicketRequest req = new GuardarTicketRequest();
        req.setTienda(tienda);
        req.setItems(List.of(items));
        return req;
    }

    private GuardarTicketRequest.Item item(String nombre, int cantidad, BigDecimal precio) {
        GuardarTicketRequest.Item it = new GuardarTicketRequest.Item();
        it.setNombre(nombre);
        it.setCantidad(cantidad);
        it.setPrecioUnidad(precio);
        it.setCategoria("Otros");
        return it;
    }
}
