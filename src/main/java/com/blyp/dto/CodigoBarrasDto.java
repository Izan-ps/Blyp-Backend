package com.blyp.dto;

import java.util.UUID;

/**
 * Resultado de buscar un código de barras.
 * {@code productoId} no es nulo si el código ya está asociado a un producto de la despensa.
 */
public record CodigoBarrasDto(String codigo, String nombre, String categoria, UUID productoId) {}
