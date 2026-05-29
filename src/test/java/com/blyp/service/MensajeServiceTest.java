package com.blyp.service;

import com.blyp.dto.MensajeDto;
import com.blyp.model.Mensaje;
import com.blyp.model.Usuario;
import com.blyp.repository.MensajeRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MensajeServiceTest {

    @Mock MensajeRepository mensajeRepository;
    @Mock UsuarioRepository usuarioRepository;
    @InjectMocks MensajeService mensajeService;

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
    void listar_devuelveMensajesDelUsuario() {
        Mensaje m = mensaje("Stock bajo: Leche", "warning");
        when(mensajeRepository.findByUsuarioIdOrderByFechaDesc(usuario.getId()))
                .thenReturn(List.of(m));

        List<MensajeDto> result = mensajeService.listar(EMAIL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).texto()).isEqualTo("Stock bajo: Leche");
        assertThat(result.get(0).tipo()).isEqualTo("warning");
    }

    @Test
    void listar_devuelveVacio_siNoHayMensajes() {
        when(mensajeRepository.findByUsuarioIdOrderByFechaDesc(usuario.getId()))
                .thenReturn(List.of());

        assertThat(mensajeService.listar(EMAIL)).isEmpty();
    }

    @Test
    void eliminar_borraElMensaje_siPerteneceAlUsuario() {
        UUID id = UUID.randomUUID();
        Mensaje m = mensaje("Aviso", "info");
        when(mensajeRepository.findByIdAndUsuarioId(id, usuario.getId())).thenReturn(Optional.of(m));

        mensajeService.eliminar(EMAIL, id);

        verify(mensajeRepository).delete(m);
    }

    @Test
    void eliminar_lanzaNotFound_siMensajeNoExiste() {
        UUID id = UUID.randomUUID();
        when(mensajeRepository.findByIdAndUsuarioId(id, usuario.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mensajeService.eliminar(EMAIL, id))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void crear_guardaMensajeConTextoYTipo() {
        ArgumentCaptor<Mensaje> captor = ArgumentCaptor.forClass(Mensaje.class);

        mensajeService.crear(usuario, "Stock bajo: Pan", "warning");

        verify(mensajeRepository).save(captor.capture());
        assertThat(captor.getValue().getTexto()).isEqualTo("Stock bajo: Pan");
        assertThat(captor.getValue().getTipo()).isEqualTo("warning");
        assertThat(captor.getValue().getUsuario()).isEqualTo(usuario);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Mensaje mensaje(String texto, String tipo) {
        Mensaje m = new Mensaje();
        m.setId(UUID.randomUUID());
        m.setUsuario(usuario);
        m.setTexto(texto);
        m.setTipo(tipo);
        m.setFecha(LocalDate.now());
        return m;
    }
}
