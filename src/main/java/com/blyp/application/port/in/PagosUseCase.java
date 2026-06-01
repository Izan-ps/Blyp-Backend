package com.blyp.application.port.in;

public interface PagosUseCase {
    String crearSesion(String email) throws Exception;
    void cancelarSuscripcion(String email) throws Exception;
    void procesarWebhook(String payload, String sigHeader);
}
