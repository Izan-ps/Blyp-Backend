package com.blyp.service;

import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemListaAutoRepository;
import com.blyp.repository.ItemListaRepository;
import com.blyp.repository.ListaRepository;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListaServiceTest {

    @Mock ListaRepository listaRepository;
    @Mock ItemListaRepository itemListaRepository;
    @Mock ItemListaAutoRepository itemListaAutoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NeveraRepository neveraRepository;
    @Mock ProductoNeveraRepository productoNeveraRepository;
    @InjectMocks ListaService listaService;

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
    }

    @Test
    void listaAuto_retornaVacio_siElUsuarioNoTieneNevera() {
        when(neveraRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.empty());

        List<Map<String, Object>> result = listaService.listaAuto(EMAIL);

        assertThat(result).isEmpty();
    }

    @Test
    void listaAuto_incluyeSoloProductosPorDebajoDelMinimo() {
        // Leche: cantidad 1, mínimo 3 → debe aparecer en la lista
        ProductoNevera bajo = productoConMinimo("Leche", new BigDecimal("1"), 3);
        // Huevos: cantidad 6, mínimo 3 → NO debe aparecer
        ProductoNevera suficiente = productoConMinimo("Huevos", new BigDecimal("6"), 3);

        when(neveraRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(nevera));
        when(productoNeveraRepository.findByNeveraId(nevera.getId()))
                .thenReturn(List.of(bajo, suficiente));

        List<Map<String, Object>> result = listaService.listaAuto(EMAIL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("nombre")).isEqualTo("Leche");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private ProductoNevera productoConMinimo(String nombre, BigDecimal cantidad, int minimo) {
        ProductoNevera p = new ProductoNevera();
        p.setId(UUID.randomUUID());
        p.setNombre(nombre);
        p.setCantidad(cantidad);
        p.setStockMinimo(minimo);
        p.setNevera(nevera);
        return p;
    }
}
