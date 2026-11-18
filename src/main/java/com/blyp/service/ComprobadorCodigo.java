package com.blyp.service;

import com.blyp.model.VerificacionEmail;
import com.blyp.repository.VerificacionEmailRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Comprueba un código de 6 cifras (verificación, segundo factor o cambio de contraseña).
 * Cada fallo cuenta y, al quinto, el código se anula: así no se puede adivinar probando
 * el millón de combinaciones aunque alguien reparta las peticiones entre muchas IP.
 * Los métodos que lo usan llevan noRollbackFor para que el fallo quede guardado.
 */
@Component
public class ComprobadorCodigo {

    static final int MAX_INTENTOS = 5;

    private final VerificacionEmailRepository repo;

    public ComprobadorCodigo(VerificacionEmailRepository repo) {
        this.repo = repo;
    }

    public void comprobar(VerificacionEmail v, String codigo, String mensajeCaducado) {
        if (v.isUsado() || v.getExpiraEn().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensajeCaducado);
        }
        boolean igual = codigo != null && MessageDigest.isEqual(
                v.getCodigo().getBytes(StandardCharsets.UTF_8), codigo.trim().getBytes(StandardCharsets.UTF_8));
        if (!igual) {
            v.setIntentos(v.getIntentos() + 1);
            if (v.getIntentos() >= MAX_INTENTOS) {
                v.setUsado(true);
                repo.save(v);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Demasiados intentos. Pide un código nuevo.");
            }
            repo.save(v);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código incorrecto");
        }
        v.setUsado(true);
        repo.save(v);
    }
}
