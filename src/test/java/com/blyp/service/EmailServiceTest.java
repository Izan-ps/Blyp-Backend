package com.blyp.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock JavaMailSender mailSender;
    @InjectMocks EmailService emailService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "from", "noreply@blyp.com");
    }

    @Test
    void enviarCodigoVerificacion_llamaAMailSender_conCodigoEnCuerpo() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);

        emailService.enviarCodigoVerificacion("dest@blyp.com", "Izan", "123456");

        verify(mailSender).send(captor.capture());
        SimpleMailMessage msg = captor.getValue();
        assertThat(msg.getTo()).contains("dest@blyp.com");
        assertThat(msg.getText()).contains("123456");
        assertThat(msg.getText()).contains("Izan");
    }

    @Test
    void enviarCodigo2FA_llamaAMailSender_conCodigoEnCuerpo() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);

        emailService.enviarCodigo2FA("dest@blyp.com", "Izan", "654321");

        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getText()).contains("654321");
    }

    @Test
    void enviarCodigoCambioPassword_llamaAMailSender_conCodigoEnCuerpo() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);

        emailService.enviarCodigoCambioPassword("dest@blyp.com", "Izan", "789012");

        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getText()).contains("789012");
    }

    @Test
    void enviarCodigoVerificacion_noLanzaExcepcion_siMailSenderFalla() {
        org.mockito.Mockito.doThrow(new RuntimeException("SMTP error"))
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        // debe capturar la excepción internamente y no propagarla
        emailService.enviarCodigoVerificacion("dest@blyp.com", "Izan", "000000");
    }
}
