package com.blyp.application.port.in;

import java.util.Map;

public interface RecetasUseCase {
    Map<String, Object> generarReceta(String email, String peticion);
}
