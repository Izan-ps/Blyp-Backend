package com.blyp.application.port.in;

import com.blyp.dto.RecurrenciaListaDto;

import java.util.List;
import java.util.UUID;

public interface RecurrenciaListaUseCase {
    List<RecurrenciaListaDto> listar(String email);
    RecurrenciaListaDto crear(String email, String nombre, int cantidad, int cadaDias);
    RecurrenciaListaDto editar(String email, UUID id, String nombre, int cantidad, int cadaDias);
    void eliminar(String email, UUID id);
}
