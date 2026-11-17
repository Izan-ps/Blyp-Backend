package com.blyp.dto;

import com.blyp.model.Movimiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Uno o varios alimentos que salen de la despensa (consumo, caducado, etc.). */
public record SalidaRequest(
        Movimiento.Origen origen,
        @NotEmpty(message = "Indica al menos un producto") @Size(max = 200) @Valid List<Linea> items
) {
    /** Se identifica el producto por id o, si no se conoce, por nombre exacto. */
    public record Linea(
            UUID productoId,
            @Size(max = 255) String nombre,
            @NotNull @DecimalMin(value = "0.001", message = "La cantidad debe ser mayor que 0") @DecimalMax("100000") BigDecimal cantidad
    ) {}

    public Movimiento.Origen origenOManual() {
        return origen != null ? origen : Movimiento.Origen.MANUAL;
    }
}
