package com.blyp.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** Campos editables de un producto. Los que lleguen a {@code null} no se tocan. */
public record EditarProductoRequest(
        @Size(min = 1, max = 255) String nombre,
        @Size(max = 100) String categoria,
        @Size(max = 20) String unidad,
        @DecimalMin(value = "0.0", message = "La cantidad no puede ser negativa") @DecimalMax("100000") BigDecimal cantidad,
        @Min(value = 0, message = "El mínimo no puede ser negativo") @Max(10000) Integer stockMinimo,
        @Min(value = 0, message = "El ideal no puede ser negativo") @Max(10000) Integer stockIdeal,
        Boolean autoCompra
) {}
