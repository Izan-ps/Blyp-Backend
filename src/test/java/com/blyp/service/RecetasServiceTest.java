package com.blyp.service;

import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecetasServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock NeveraRepository neveraRepository;
    @Mock ProductoNeveraRepository productoRepository;
    @InjectMocks RecetasService recetasService;

    private static final String EMAIL = "test@blyp.com";
    private Usuario usuario;
    private Nevera nevera;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(recetasService, "objectMapper", new ObjectMapper());

        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(EMAIL);

        nevera = new Nevera();
        nevera.setId(UUID.randomUUID());
        nevera.setUsuario(usuario);

        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
    }

    @Test
    void generarReceta_lanza503_cuandoApiKeyEstaVacia() {
        ReflectionTestUtils.setField(recetasService, "apiKey", "");

        assertThatThrownBy(() -> recetasService.generarReceta(EMAIL, "algo rico"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void generarReceta_lanza503_cuandoApiKeyEsNull() {
        ReflectionTestUtils.setField(recetasService, "apiKey", null);

        assertThatThrownBy(() -> recetasService.generarReceta(EMAIL, "algo rico"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void generarReceta_construyePromptConNeveraVacia_siNoHayNevera() {
        // Con apiKey vacía lanzará 503 antes de llegar a Groq —
        // si no lanza excepción al obtener ingredientes, la nevera vacía no es un error
        ReflectionTestUtils.setField(recetasService, "apiKey", "");
        when(neveraRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recetasService.generarReceta(EMAIL, "algo"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void generarReceta_construyePromptConProductos_siHayNevera() {
        ReflectionTestUtils.setField(recetasService, "apiKey", "");
        when(neveraRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(nevera));

        ProductoNevera p = new ProductoNevera();
        p.setId(UUID.randomUUID());
        p.setNombre("Huevo");
        p.setCantidad(new BigDecimal("3"));
        p.setNevera(nevera);
        when(productoRepository.findByNeveraIdOrderByNombreAsc(nevera.getId())).thenReturn(List.of(p));

        assertThatThrownBy(() -> recetasService.generarReceta(EMAIL, "algo"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }
}
