package com.blyp.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", "test-secret-key-blyp-32-chars-minimum");
        ReflectionTestUtils.setField(jwtService, "expiration", 86400000L);
    }

    private UserDetails usuario(String email) {
        return User.withUsername(email).password("pass").roles("USER").build();
    }

    @Test
    void generarToken_contieneEmailComoSubject() {
        String token = jwtService.generarToken(usuario("test@blyp.com"));

        assertThat(token).isNotBlank();
        assertThat(jwtService.extraerEmail(token)).isEqualTo("test@blyp.com");
    }

    @Test
    void esTokenValido_retornaTrue_paraTokenCorrecto() {
        UserDetails u = usuario("test@blyp.com");

        assertThat(jwtService.esTokenValido(jwtService.generarToken(u), u)).isTrue();
    }

    @Test
    void esTokenValido_retornaFalse_paraDistintoUsuario() {
        UserDetails u1 = usuario("a@blyp.com");
        UserDetails u2 = usuario("b@blyp.com");

        assertThat(jwtService.esTokenValido(jwtService.generarToken(u1), u2)).isFalse();
    }
}
