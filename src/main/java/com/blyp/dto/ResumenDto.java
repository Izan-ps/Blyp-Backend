package com.blyp.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ResumenDto(
        int productos,
        int bajoMinimo,
        int enLista,
        long entradasSemana,
        long salidasSemana,
        LocalDateTime ultimaCompra,
        List<Consumo> masConsumidos
) {
    public record Consumo(String nombre, BigDecimal cantidad) {}
}
