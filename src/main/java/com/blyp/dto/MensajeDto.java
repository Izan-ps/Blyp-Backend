package com.blyp.dto;

import com.blyp.model.Mensaje;
import java.time.LocalDate;
import java.util.UUID;

public record MensajeDto(UUID id, String texto, String tipo, LocalDate fecha, boolean leido) {

    public static MensajeDto desde(Mensaje m) {
        return new MensajeDto(m.getId(), m.getTexto(), m.getTipo(), m.getFecha(), m.isLeido());
    }
}
