package com.blyp.service;

import com.blyp.dto.PerfilDto;
import com.blyp.model.Role;
import com.blyp.model.Usuario;
import com.blyp.model.VerificacionEmail;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CuentaServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock VerificacionEmailRepository verificacionRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock BorradoDatos borradoDatos;
    @InjectMocks CuentaService cuentaService;

    private static final String EMAIL = "test@blyp.com";
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(EMAIL);
        usuario.setNombre("Test");
        usuario.setRole(Role.ROLE_USER);
        usuario.setHas2fa(false);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
    }

    @Test
    void getPerfil_devuelveDatosDelUsuario() {
        PerfilDto perfil = cuentaService.getPerfil(EMAIL);

        assertThat(perfil.email()).isEqualTo(EMAIL);
        assertThat(perfil.nombre()).isEqualTo("Test");
        assertThat(perfil.has2fa()).isFalse();
    }

    @Test
    void toggle2fa_activaCuandoEstabaDesactivado() {
        boolean resultado = cuentaService.toggle2fa(EMAIL);

        assertThat(resultado).isTrue();
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void toggle2fa_desactivaCuandoEstabaActivado() {
        usuario.setHas2fa(true);

        boolean resultado = cuentaService.toggle2fa(EMAIL);

        assertThat(resultado).isFalse();
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void solicitarCambioPassword_guarda_verificacionYEnviaEmail() {
        when(verificacionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        cuentaService.solicitarCambioPassword(EMAIL);

        verify(verificacionRepository).save(any(VerificacionEmail.class));
        verify(emailService).enviarCodigoCambioPassword(eq(EMAIL), any(), any());
    }

    @Test
    void cambiarPassword_actualizaHash_siCodigoEsCorrecto() {
        VerificacionEmail v = verificacion("123456", false, LocalDateTime.now().plusMinutes(1));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));
        when(passwordEncoder.encode("NuevaPass1!")).thenReturn("nuevo-hash");
        when(verificacionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        cuentaService.cambiarPassword(EMAIL, "123456", "NuevaPass1!");

        assertThat(usuario.getPasswordHash()).isEqualTo("nuevo-hash");
        assertThat(v.isUsado()).isTrue();
    }

    @Test
    void cambiarPassword_lanzaBadRequest_siCodigoCaducado() {
        VerificacionEmail v = verificacion("123456", false, LocalDateTime.now().minusMinutes(5));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));

        assertThatThrownBy(() -> cuentaService.cambiarPassword(EMAIL, "123456", "NuevaPass1!"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void cambiarPassword_lanzaBadRequest_siCodigoIncorrecto() {
        VerificacionEmail v = verificacion("999999", false, LocalDateTime.now().plusMinutes(1));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));

        assertThatThrownBy(() -> cuentaService.cambiarPassword(EMAIL, "111111", "NuevaPass1!"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void eliminarCuenta_borraDatosVerificacionesYUsuario() {
        cuentaService.eliminarCuenta(EMAIL);

        verify(borradoDatos).borrarTodo(usuario);
        verify(verificacionRepository).deleteByUsuarioId(usuario.getId());
        verify(usuarioRepository).delete(usuario);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private VerificacionEmail verificacion(String codigo, boolean usado, LocalDateTime expira) {
        VerificacionEmail v = new VerificacionEmail();
        v.setUsuario(usuario);
        v.setCodigo(codigo);
        v.setUsado(usado);
        v.setExpiraEn(expira);
        return v;
    }

    // ── Foto de perfil ────────────────────────────────────────────────────────

    private static final String JPG = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(
            new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1, 1});

    @Test
    void cambiarFoto_guardaUnaImagenValida() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        cuentaService.cambiarFoto(EMAIL, JPG);
        assertThat(usuario.getFoto()).isEqualTo(JPG);
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void cambiarFoto_null_laQuita() {
        usuario.setFoto(JPG);
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        cuentaService.cambiarFoto(EMAIL, null);
        assertThat(usuario.getFoto()).isNull();
    }

    @Test
    void cambiarFoto_rechazaLoQueNoEsImagen() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        String falsa = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString("<script>alert(1)</script>".getBytes());
        assertThatThrownBy(() -> cuentaService.cambiarFoto(EMAIL, falsa)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> cuentaService.cambiarFoto(EMAIL, "data:image/svg+xml;base64,PHN2Zz4=")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> cuentaService.cambiarFoto(EMAIL, "https://ejemplo.com/a.jpg")).isInstanceOf(ResponseStatusException.class);
        assertThat(usuario.getFoto()).isNull();
    }

    @Test
    void cambiarFoto_rechazaLasDemasiadoGrandes() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        String grande = JPG + "A".repeat(CuentaService.FOTO_MAX);
        assertThatThrownBy(() -> cuentaService.cambiarFoto(EMAIL, grande)).isInstanceOf(ResponseStatusException.class);
    }
}
