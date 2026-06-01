package com.blyp.application.port.in;

import java.util.Map;

public interface TicketUseCase {
    Map<String, Object> analizarTicket(String imagenBase64);
}
