package com.blyp.controller;

import com.blyp.dto.ContactRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

@RestController
public class ContactController {

    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String adminEmail;

    @PostMapping("/api/contacto")
    public ResponseEntity<Void> contacto(@Valid @RequestBody ContactRequest req) {
        if (mailSender != null && !adminEmail.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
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
