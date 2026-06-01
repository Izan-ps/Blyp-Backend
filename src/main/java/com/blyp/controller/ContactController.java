package com.blyp.controller;

import com.blyp.dto.ContactRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Contacto", description = "Formulario de contacto: envía el mensaje al email de administración o lo registra en logs")
@RestController
public class ContactController {

    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.mail.admin:}")
    private String adminEmail;

    @Value("${app.mail.from:}")
    private String fromEmail;

    @SecurityRequirements
    @Operation(summary = "Enviar mensaje de contacto", description = "En producción envía un email al administrador; en desarrollo registra el mensaje en los logs")
    @ApiResponse(responseCode = "200", description = "Mensaje recibido y procesado")
    @PostMapping("/api/contacto")
    public ResponseEntity<Void> contacto(@Valid @RequestBody ContactRequest req) {
        if (mailSender != null && !adminEmail.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(fromEmail.isBlank() ? adminEmail : fromEmail);
                msg.setTo(adminEmail);
                msg.setReplyTo(req.getEmail());
                msg.setSubject("[Blyp Contacto] " + req.getAsunto());
                msg.setText(
                    "De: " + req.getNombre() + " <" + req.getEmail() + ">\n" +
                    "Asunto: " + req.getAsunto() + "\n\n" +
                    req.getMensaje()
                );
                mailSender.send(msg);
            } catch (Exception e) {
                log.warn("No se pudo enviar email de contacto: {}", e.getMessage());
            }
        } else {
            log.info("[Contacto] {} <{}> — {} | {}", req.getNombre(), req.getEmail(), req.getAsunto(), req.getMensaje());
        }
        return ResponseEntity.ok().build();
    }
}
