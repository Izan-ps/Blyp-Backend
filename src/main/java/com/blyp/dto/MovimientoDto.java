package com.blyp.dto;

import com.blyp.model.Movimiento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record MovimientoDto(
        UUID id,
        UUID productoId,
        String nombre,
        Movimiento.Tipo tipo,
        Movimiento.Origen origen,
        BigDecimal cantidad,
        LocalDateTime fecha
) {
    public static MovimientoDto desde(Movimiento m) {
        return new MovimientoDto(m.getId(), m.getProductoId(), m.getNombre(), m.getTipo(),
                m.getOrigen(), m.getCantidad().stripTrailingZeros(), m.getFecha());
    }
}
