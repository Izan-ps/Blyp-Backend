package com.blyp.application.port.in;

import com.blyp.dto.GuardarTicketRequest;

import java.util.Map;

public interface GastosUseCase {
    Map<String, Object> getGastos(String email, String periodo);
    Map<String, Object> guardarTicket(String email, GuardarTicketRequest request);
}
