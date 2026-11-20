package com.blyp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Envía los correos con códigos.
 * <p>
 * En producción va por la API HTTPS de Resend: Render (plan gratuito) bloquea los puertos SMTP
 * desde septiembre de 2025 y el envío por SMTP se quedaba colgado, bloqueando el registro.
 * Sin clave de Resend (desarrollo) usa SMTP con JavaMailSender y escribe el código en el log.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final RestClient resend;

    @Value("${app.mail.from:${spring.mail.username}}")
    private String from;

    @Value("${app.mail.resend-api-key:}")
    private String resendApiKey;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.resend = RestClient.builder()
                .baseUrl("https://api.resend.com")
                .requestFactory(factory)
                .build();
    }

    /** Envía el código de verificación de email al nuevo usuario. */
    public void enviarCodigoVerificacion(String destinatario, String nombre, String codigo) {
        enviar(destinatario, "Blyp — Verifica tu cuenta",
                "Hola " + nombre + ",\n\n" +
                "Tu código de verificación es:\n\n" +
                "  " + codigo + "\n\n" +
                "Este código caduca en 10 minutos.\n\n" +
                "Si no has creado una cuenta en Blyp, ignora este mensaje.\n\n" +
                "— El equipo de Blyp",
                "verificación", codigo);
    }

    /** Envía el código de segundo factor (2FA) al email del usuario. */
    public void enviarCodigo2FA(String destinatario, String nombre, String codigo) {
        enviar(destinatario, "Blyp — Código de inicio de sesión",
                "Hola " + nombre + ",\n\n" +
                "Tu código de verificación para iniciar sesión es:\n\n" +
                "  " + codigo + "\n\n" +
                "Este código caduca en 10 minutos.\n\n" +
                "Si no has intentado iniciar sesión, cambia tu contraseña inmediatamente.\n\n" +
                "— El equipo de Blyp",
                "2FA", codigo);
    }

    /** Envía el código de verificación para cambio de contraseña al email del usuario. */
    public void enviarCodigoCambioPassword(String destinatario, String nombre, String codigo) {
        enviar(destinatario, "Blyp — Código para cambiar contraseña",
                "Hola " + nombre + ",\n\n" +
                "Has solicitado cambiar tu contraseña. Tu código es:\n\n" +
                "  " + codigo + "\n\n" +
                "Este código caduca en 10 minutos.\n\n" +
                "Si no has solicitado este cambio, ignora este mensaje.\n\n" +
                "— El equipo de Blyp",
                "cambio de contraseña", codigo);
    }

    /** Nunca lanza: si el correo falla se registra el error y el usuario puede pedir otro código. */
    private void enviar(String destinatario, String asunto, String texto, String tipo, String codigo) {
        boolean porResend = resendApiKey != null && !resendApiKey.isBlank();
        if (!porResend) {
            // Solo en desarrollo: en producción los códigos no deben acabar en los logs.
            log.info(">>> CÓDIGO {} para {} : {}", tipo, destinatario, codigo);
        }
        try {
            if (porResend) {
                resend.post()
                        .uri("/emails")
                        .header("Authorization", "Bearer " + resendApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of(
                                "from", "Blyp <" + from + ">",
                                "to", List.of(destinatario),
                                "subject", asunto,
                                "text", texto))
                        .retrieve()
                        .toBodilessEntity();
            } else {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(from);
                msg.setTo(destinatario);
                msg.setSubject(asunto);
                msg.setText(texto);
                mailSender.send(msg);
            }
        } catch (Exception e) {
            log.error("Error al enviar email de {}: {}", tipo, e.getMessage());
        }
    }
}
