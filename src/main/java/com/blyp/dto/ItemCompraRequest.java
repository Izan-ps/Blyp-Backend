package com.blyp.dto;

import jakarta.validation.constraints.*;

public record ItemCompraRequest(
        @NotBlank(message = "Escribe qué quieres comprar") @Size(max = 255) String nombre,
        @Min(value = 1, message = "La cantidad mínima es 1") @Max(1000) Integer cantidad
) {
    public int cantidadOUno() {
        return cantidad != null ? cantidad : 1;
    }
}
