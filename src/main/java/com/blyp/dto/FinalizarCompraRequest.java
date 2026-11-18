package com.blyp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/** Lo que se ha comprado de verdad: entra en la despensa y sale de la lista. */
public record FinalizarCompraRequest(
        @Size(max = 100) String tienda,
        @NotEmpty(message = "Marca al menos un producto comprado") @Size(max = 300) @Valid List<Linea> items
) {
    /** {@code itemId} es el id de la línea de la lista ("auto-…" o el id del artículo manual). */
    public record Linea(
            @Size(max = 64) String itemId,
            @NotBlank @Size(max = 255) String nombre,
            @NotNull @DecimalMin("0.001") @DecimalMax("100000") BigDecimal cantidad
    ) {}
}
