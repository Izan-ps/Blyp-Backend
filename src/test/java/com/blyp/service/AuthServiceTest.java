package com.blyp.service;

import com.blyp.dto.AuthResponse;
import com.blyp.dto.RegisterRequest;
import com.blyp.model.Role;
import com.blyp.model.Usuario;
import com.blyp.model.VerificacionEmail;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import com.blyp.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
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
class AuthServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock VerificacionEmailRepository verificacionRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock AuthenticationManager authenticationManager;
    @Mock EmailService emailService;
    @InjectMocks AuthService authService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("test@blyp.com");
        usuario.setNombre("Test");
        usuario.setRole(Role.ROLE_USER);
        usuario.setVerificado(true);
    }

    @Test
    void register_lanzaConflict_siEmailYaExiste() {
        when(usuarioRepository.existsByEmail("test@blyp.com")).thenReturn(true);

        RegisterRequest req = new RegisterRequest();
        req.setEmail("test@blyp.com");
        req.setNombre("Test");
        req.setPassword("Password1!");

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void register_guardaUsuarioYEnviaCodigo_conDatosValidos() {
        when(usuarioRepository.existsByEmail("nuevo@blyp.com")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("hash");
        when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificacionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegisterRequest req = new RegisterRequest();
        req.setEmail("nuevo@blyp.com");
        req.setNombre("Nuevo");
        req.setPassword("Password1!");

        authService.register(req);

        verify(usuarioRepository).save(any(Usuario.class));
        verify(emailService).enviarCodigoVerificacion(eq("nuevo@blyp.com"), any(), any());
    }

    @Test
    void verificarEmail_lanzaNotFound_siUsuarioNoExiste() {
        when(usuarioRepository.findByEmail("no@blyp.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.verificarEmail("no@blyp.com", "123456"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void verificarEmail_devuelveToken_siCodigoEsCorrecto() {
        usuario.setVerificado(false);
        VerificacionEmail v = verificacion("123456", false, LocalDateTime.now().plusMinutes(1));

        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));
        when(verificacionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generarToken(usuario)).thenReturn("jwt-token");

        AuthResponse result = authService.verificarEmail("test@blyp.com", "123456");

        assertThat(result.token()).isEqualTo("jwt-token");
    }

    @Test
    void verificarEmail_lanzaBadRequest_siCodigoCaducado() {
        usuario.setVerificado(false);
        VerificacionEmail v = verificacion("123456", false, LocalDateTime.now().minusMinutes(1));

        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));

        assertThatThrownBy(() -> authService.verificarEmail("test@blyp.com", "123456"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void verificarEmail_lanzaBadRequest_siCodigoIncorrecto() {
        usuario.setVerificado(false);
        VerificacionEmail v = verificacion("999999", false, LocalDateTime.now().plusMinutes(1));

        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));

        assertThatThrownBy(() -> authService.verificarEmail("test@blyp.com", "111111"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void verificarEmail_noDaSesion_siLaCuentaYaEstaVerificada() {
        // Antes devolvía un token sin mirar el código: bastaba con saber el email para entrar en la cuenta
        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> authService.verificarEmail("test@blyp.com", "cualquier"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
        verify(jwtService, never()).generarToken(any());
    }

    @Test
    void verificarEmail_anulaElCodigo_alQuintoIntentoFallido() {
        usuario.setVerificado(false);
        VerificacionEmail v = verificacion("999999", false, LocalDateTime.now().plusMinutes(5));
        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId())).thenReturn(Optional.of(v));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.verificarEmail("test@blyp.com", "111111"))
                    .isInstanceOf(ResponseStatusException.class);
        }
        assertThat(v.isUsado()).isTrue();
        // Ni siquiera el código bueno vale ya
        assertThatThrownBy(() -> authService.verificarEmail("test@blyp.com", "999999"))
                .isInstanceOf(ResponseStatusException.class);
        verify(jwtService, never()).generarToken(any());
    }

    @Test
    void reenviarVerificacion_lanzaBadRequest_siCuentaYaVerificada() {
        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> authService.reenviarVerificacion("test@blyp.com"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void verificar2fa_lanzaBadRequest_siCodigoUsado() {
        VerificacionEmail v = verificacion("123456", true, LocalDateTime.now().plusMinutes(1));

        when(usuarioRepository.findByEmail("test@blyp.com")).thenReturn(Optional.of(usuario));
        when(verificacionRepository.findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()))
                .thenReturn(Optional.of(v));

        assertThatThrownBy(() -> authService.verificar2fa("test@blyp.com", "123456"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(400));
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
}
