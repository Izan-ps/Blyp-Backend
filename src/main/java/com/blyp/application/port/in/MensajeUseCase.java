package com.blyp.application.port.in;

import com.blyp.dto.MensajeDto;

import java.util.List;
import java.util.UUID;

public interface MensajeUseCase {
    List<MensajeDto> listar(String email);
    void eliminar(String email, UUID id);
}
