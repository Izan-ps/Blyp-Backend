package com.blyp.application.port.in;

import java.util.Map;

/** Resumen de lo gastado en comida (Pro), calculado a partir de los tickets guardados. */
public interface GastosUseCase {
    Map<String, Object> getGastos(String email, String periodo);
}
