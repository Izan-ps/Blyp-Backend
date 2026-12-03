package com.blyp.application.port.in;

import java.util.List;
import java.util.Map;

public interface TicketUseCase {
    Map<String, Object> analizarTicket(String imagenBase64, List<String> nombresDespensa);

    /** Alimentos que se ven en una foto de la nevera, el congelador o un armario. */
    Map<String, Object> analizarDespensa(String imagenBase64, List<String> nombresDespensa);

    /** Nombre de casa de un producto leído por código de barras; si no puede, devuelve el original. */
    String nombreComun(String nombreProducto, String categoria, List<String> nombresDespensa);
}
