package com.blyp.dto;

import java.time.LocalDate;
import java.util.UUID;

public record RecurrenciaListaDto(
        UUID id,
        String nombre,
        int cantidad,
        int cadaDias,
        LocalDate ultimoAñadido,
        LocalDate proximoAñadido
) {}
