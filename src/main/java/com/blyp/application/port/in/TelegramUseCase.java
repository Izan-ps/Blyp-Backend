package com.blyp.application.port.in;

import java.util.Map;

public interface TelegramUseCase {
    void procesarUpdate(Map<String, Object> update);
    String generarCodigoVinculacion(String email);
    boolean tieneCuentaVinculada(String email);
    void desvincular(String email);
}
