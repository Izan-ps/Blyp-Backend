package com.blyp.dto;

import com.blyp.model.ProductoNevera;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record ProductoDto(
        UUID id,
        String nombre,
        BigDecimal cantidad,
        String unidad,
        String categoria,
        String codigoBarras,
        Integer stockMinimo,
        Integer stockIdeal,
        boolean autoCompra,
        boolean bajoMinimo,
        LocalDateTime actualizadoEn
) {
    public static ProductoDto desde(ProductoNevera p) {
        return new ProductoDto(
                p.getId(), p.getNombre(), p.getCantidad().stripTrailingZeros(), p.getUnidad(), p.getCategoria(),
                p.getCodigoBarras(), p.getStockMinimo(), p.getStockIdeal(),
                p.participaEnCompraAutomatica(), p.necesitaReponer(), p.getActualizadoEn());
    }
}
