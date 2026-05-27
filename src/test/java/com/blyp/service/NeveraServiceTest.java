package com.blyp.service;

import com.blyp.dto.ProductoNeveraDto;
import com.blyp.dto.ProductoRequest;
import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NeveraServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock NeveraRepository neveraRepository;
    @Mock ProductoNeveraRepository productoRepository;
    @Mock MensajeService mensajeService;
    @InjectMocks NeveraService neveraService;

    private static final String EMAIL = "test@blyp.com";
    private Usuario usuario;
    private Nevera nevera;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(EMAIL);

        nevera = new Nevera();
        nevera.setId(UUID.randomUUID());
        nevera.setUsuario(usuario);

        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(neveraRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(nevera));
    }

    @Test
    void listarProductos_retornaListaVacia_siNoHayProductos() {
        when(productoRepository.findByNeveraId(nevera.getId())).thenReturn(List.of());

        List<ProductoNeveraDto> result = neveraService.listarProductos(EMAIL);

        assertThat(result).isEmpty();
    }

    @Test
    void añadirProducto_creaProductoNuevo_siNoExiste() {
        ProductoRequest request = new ProductoRequest();
        request.setNombre("Leche");
        request.setCantidad(new BigDecimal("2"));

        when(productoRepository.findByNeveraIdAndNombreIgnoreCase(nevera.getId(), "Leche"))
                .thenReturn(Optional.empty());

        ProductoNevera guardado = producto("Leche", new BigDecimal("2"));
        when(productoRepository.save(any())).thenReturn(guardado);

        ProductoNeveraDto result = neveraService.añadirProducto(EMAIL, request);

        assertThat(result.getNombre()).isEqualTo("Leche");
        assertThat(result.getCantidad()).isEqualByComparingTo(new BigDecimal("2"));
    }

    @Test
    void añadirProducto_incrementaCantidad_siYaExiste() {
        // Producto existente con cantidad 2; se añaden 3 más → resultado 5
        ProductoNevera existente = producto("Leche", new BigDecimal("2"));

        ProductoRequest request = new ProductoRequest();
        request.setNombre("Leche");
        request.setCantidad(new BigDecimal("3"));

        when(productoRepository.findByNeveraIdAndNombreIgnoreCase(nevera.getId(), "Leche"))
                .thenReturn(Optional.of(existente));

        ProductoNevera actualizado = producto("Leche", new BigDecimal("5"));
        when(productoRepository.save(any())).thenReturn(actualizado);

        ProductoNeveraDto result = neveraService.añadirProducto(EMAIL, request);

        assertThat(result.getCantidad()).isEqualByComparingTo(new BigDecimal("5"));
    }

    @Test
    void editarProducto_lanzaForbidden_siProductoEsDeOtroUsuario() {
        Usuario otro = new Usuario();
        otro.setId(UUID.randomUUID());
        otro.setEmail("otro@blyp.com");

        Nevera neveraOtro = new Nevera();
        neveraOtro.setId(UUID.randomUUID());
        neveraOtro.setUsuario(otro);

        ProductoNevera producto = producto("Leche", BigDecimal.ONE);
        producto.setNevera(neveraOtro);

        when(productoRepository.findById(producto.getId())).thenReturn(Optional.of(producto));

        ProductoRequest request = new ProductoRequest();
        request.setNombre("Leche");
        request.setCantidad(BigDecimal.TWO);

        assertThatThrownBy(() -> neveraService.editarProducto(EMAIL, producto.getId(), request))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex ->
                    assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(403)
                );
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private ProductoNevera producto(String nombre, BigDecimal cantidad) {
        ProductoNevera p = new ProductoNevera();
        p.setId(UUID.randomUUID());
        p.setNombre(nombre);
        p.setCantidad(cantidad);
        p.setNevera(nevera);
        return p;
    }
}
