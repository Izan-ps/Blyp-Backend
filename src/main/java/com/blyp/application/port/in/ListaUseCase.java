package com.blyp.application.port.in;

import com.blyp.dto.ListaDto;
import com.blyp.dto.ListaRequest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ListaUseCase {
    List<ListaDto> listar(String email);
    ListaDto crear(String email, ListaRequest request);
    ListaDto editar(String email, UUID id, ListaRequest request);
    void eliminar(String email, UUID id);
    List<Map<String, Object>> listaAuto(String email);
    Map<String, Object> añadirItemAuto(String email, String nombre, int cantidad);
    void eliminarItemAuto(String email, UUID itemId);
}
