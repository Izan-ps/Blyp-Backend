package com.blyp.dto;

import com.blyp.model.Movimiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/** Una o varias entradas de alimentos en la despensa (compra, ticket, escáner o a mano). */
public record EntradaRequest(
        Movimiento.Origen origen,
        @Size(max = 100) String tienda,
        @NotEmpty(message = "Añade al menos un producto") @Size(max = 200) @Valid List<Linea> items
) {
    public record Linea(
            @NotBlank(message = "El nombre no puede estar vacío") @Size(max = 255) String nombre,
            @NotNull @DecimalMin(value = "0.001", message = "La cantidad debe ser mayor que 0") @DecimalMax("100000") BigDecimal cantidad,
            @Size(max = 100) String categoria,
            @Size(max = 20) String unidad,
            @Size(max = 50) String codigoBarras,
            @DecimalMin("0.0") BigDecimal precioUnidad
    ) {}

    public Movimiento.Origen origenOManual() {
        return origen != null ? origen : Movimiento.Origen.MANUAL;
    }
}
