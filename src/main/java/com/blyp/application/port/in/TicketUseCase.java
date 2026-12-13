package com.blyp.application.port.in;

import java.util.List;
import java.util.Map;

public interface TicketUseCase {
    Map<String, Object> analizarTicket(String imagenBase64, List<String> nombresDespensa);

    /** Lo que dice (audio) o escribe (texto) que tiene en casa → {texto, items}. Basta con uno de los dos. */
    Map<String, Object> analizarDictado(String audioBase64, String texto, List<String> nombresDespensa);

    /** Nombre de casa de un producto leído por código de barras; si no puede, devuelve el original. */
    String nombreComun(String nombreProducto, String categoria, List<String> nombresDespensa);
}
