package com.blyp.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Línea de la lista de la compra.
 * <ul>
 *   <li>{@code tipo = "auto"}: sale del stock (el producto ha llegado a su mínimo). {@code id} es {@code "auto-<productoId>"}.</li>
 *   <li>{@code tipo = "manual"}: la ha añadido el usuario. {@code id} es el id del artículo.</li>
 * </ul>
 */
public record ItemCompraDto(
        String id,
        String tipo,
        String nombre,
        BigDecimal cantidad,
        String unidad,
        String categoria,
        UUID productoId,
        BigDecimal stockActual,
        Integer stockMinimo
) {}
