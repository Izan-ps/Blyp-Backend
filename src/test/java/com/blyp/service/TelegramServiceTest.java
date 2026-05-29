package com.blyp.service;

import com.blyp.model.TelegramCuenta;
import com.blyp.model.Usuario;
import com.blyp.repository.TelegramCuentaRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TelegramServiceTest {

    @Mock TelegramCuentaRepository telegramCuentaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NeveraService neveraService;
    @Mock ListaService listaService;
    @Mock GastosService gastosService;
    @Mock MensajeService mensajeService;
    @Mock RecetasService recetasService;
    @InjectMocks TelegramService telegramService;

    private static final String EMAIL = "test@blyp.com";
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        // TelegramService construye ObjectMapper internamente, no necesita inyección
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(EMAIL);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
    }

    @Test
    void generarCodigoVinculacion_devuelveCodigo6Caracteres() {
        String codigo = telegramService.generarCodigoVinculacion(EMAIL);

        assertThat(codigo).hasSize(6);
        assertThat(codigo).isUpperCase();
    }

    @Test
    void generarCodigoVinculacion_devuelveCodigosDistintosEnCadasLlamada() {
        String c1 = telegramService.generarCodigoVinculacion(EMAIL);
        String c2 = telegramService.generarCodigoVinculacion(EMAIL);

        // No es estrictamente imposible que coincidan, pero la probabilidad es 1/(36^6)
        assertThat(c1).isNotEqualTo(c2);
    }

    @Test
    void tieneCuentaVinculada_devuelveTrue_siExisteVinculo() {
        when(telegramCuentaRepository.existsByUsuarioId(usuario.getId())).thenReturn(true);

        assertThat(telegramService.tieneCuentaVinculada(EMAIL)).isTrue();
    }

    @Test
    void tieneCuentaVinculada_devuelveFalse_siNoHayVinculo() {
        when(telegramCuentaRepository.existsByUsuarioId(usuario.getId())).thenReturn(false);

        assertThat(telegramService.tieneCuentaVinculada(EMAIL)).isFalse();
    }

    @Test
    void tieneCuentaVinculada_devuelveFalse_siUsuarioNoExiste() {
        when(usuarioRepository.findByEmail("noexiste@blyp.com")).thenReturn(Optional.empty());

        assertThat(telegramService.tieneCuentaVinculada("noexiste@blyp.com")).isFalse();
    }

    @Test
    void desvincular_eliminaLaCuenta_siExiste() {
        TelegramCuenta cuenta = new TelegramCuenta();
        cuenta.setUsuario(usuario);
        cuenta.setChatId("12345");
        when(telegramCuentaRepository.findByUsuarioId(usuario.getId()))
                .thenReturn(Optional.of(cuenta));

        telegramService.desvincular(EMAIL);

        verify(telegramCuentaRepository).delete(cuenta);
    }

    @Test
    void desvincular_noHaceNada_siNoHayVinculo() {
        when(telegramCuentaRepository.findByUsuarioId(usuario.getId()))
                .thenReturn(Optional.empty());

        telegramService.desvincular(EMAIL);

        verify(telegramCuentaRepository, never()).delete(any());
    }
}
