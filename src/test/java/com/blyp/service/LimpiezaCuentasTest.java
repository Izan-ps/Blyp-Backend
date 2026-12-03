package com.blyp.service;

import com.blyp.model.Usuario;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LimpiezaCuentasTest {

    @Mock UsuarioRepository usuarios;
    @Mock VerificacionEmailRepository verificaciones;
    @Mock BorradoDatos borradoDatos;
    @InjectMocks LimpiezaCuentas limpieza;

    @Test
    void borraLasCuentasSinVerificarDeMasDeUnaSemana() {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        when(usuarios.findByVerificadoFalseAndCreatedAtBefore(any())).thenReturn(List.of(u));

        assertThat(limpieza.borrarSinVerificar()).isEqualTo(1);

        ArgumentCaptor<LocalDateTime> limite = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(usuarios).findByVerificadoFalseAndCreatedAtBefore(limite.capture());
        assertThat(limite.getValue()).isBefore(LocalDateTime.now().minusDays(LimpiezaCuentas.DIAS - 1));
        assertThat(limite.getValue()).isAfter(LocalDateTime.now().minusDays(LimpiezaCuentas.DIAS + 1));
        var orden = inOrder(borradoDatos, verificaciones, usuarios);
        orden.verify(borradoDatos).borrarTodo(u);
        orden.verify(verificaciones).deleteByUsuarioId(u.getId());
        orden.verify(usuarios).delete(u);
    }

    @Test
    void sinCuentasViejasNoBorraNada() {
        when(usuarios.findByVerificadoFalseAndCreatedAtBefore(any())).thenReturn(List.of());
        assertThat(limpieza.borrarSinVerificar()).isZero();
        verify(usuarios, never()).delete(any());
        verifyNoInteractions(borradoDatos, verificaciones);
    }
}
