package com.blyp.service;

import com.blyp.model.Usuario;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HogarServiceTest {

    @Mock UsuarioRepository usuarios;
    @Mock NeveraRepository neveras;
    @Mock CreadorDespensa creador;

    private Usuario usuario(String email) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setEmail(email);
        u.setNombre(email);
        return u;
    }

    @Test
    void quienCompartecasaTrabajaConLosDatosDelDueno() {
        Usuario dueno = usuario("dueno@x.es");
        Usuario pareja = usuario("pareja@x.es");
        pareja.setHogarDe(dueno.getId());
        when(usuarios.findByEmail("pareja@x.es")).thenReturn(Optional.of(pareja));
        when(usuarios.findById(dueno.getId())).thenReturn(Optional.of(dueno));

        // Así despensa, lista, tickets (y su cupo) son los de la casa, no uno por persona
        assertThat(new Propietarios(usuarios, neveras, creador).usuario("pareja@x.es")).isSameAs(dueno);
    }

    @Test
    void unirseConElCodigoDeLaCasa() {
        Usuario dueno = usuario("dueno@x.es");
        dueno.setCodigoHogar("ABCD2345");
        Usuario yo = usuario("yo@x.es");
        when(usuarios.findByEmail("yo@x.es")).thenReturn(Optional.of(yo));
        when(usuarios.findByCodigoHogar("ABCD2345")).thenReturn(Optional.of(dueno));
        when(usuarios.findByHogarDe(yo.getId())).thenReturn(List.of());
        when(usuarios.countByHogarDe(dueno.getId())).thenReturn(1L);

        new HogarService(usuarios).unirse("yo@x.es", " abcd-2345 ");

        assertThat(yo.getHogarDe()).isEqualTo(dueno.getId());
    }

    @Test
    void noSePuedeUnirConSuPropioCodigoNiAUnaCasaLlena() {
        Usuario yo = usuario("yo@x.es");
        yo.setCodigoHogar("MIOMIO22");
        when(usuarios.findByEmail("yo@x.es")).thenReturn(Optional.of(yo));
        when(usuarios.findByCodigoHogar("MIOMIO22")).thenReturn(Optional.of(yo));
        assertThatThrownBy(() -> new HogarService(usuarios).unirse("yo@x.es", "MIOMIO22")).isInstanceOf(ResponseStatusException.class);

        Usuario dueno = usuario("lleno@x.es");
        when(usuarios.findByCodigoHogar("LLENO222")).thenReturn(Optional.of(dueno));
        when(usuarios.findByHogarDe(yo.getId())).thenReturn(List.of());
        when(usuarios.countByHogarDe(dueno.getId())).thenReturn((long) HogarService.MAXIMO - 1);
        assertThatThrownBy(() -> new HogarService(usuarios).unirse("yo@x.es", "LLENO222")).isInstanceOf(ResponseStatusException.class);
        assertThat(yo.getHogarDe()).isNull();
    }
}
