package com.blyp.application.port.in;

import com.blyp.dto.FinalizarCompraRequest;
import com.blyp.dto.ItemCompraDto;
import com.blyp.dto.ItemCompraRequest;

import java.util.List;
import java.util.UUID;

/** Lista de la compra: lo que falta según el stock más lo que se añade a mano. */
public interface CompraUseCase {
    List<ItemCompraDto> obtener(String email);
    List<ItemCompraDto> anadir(String email, ItemCompraRequest request);
    List<ItemCompraDto> editar(String email, UUID itemId, ItemCompraRequest request);
    List<ItemCompraDto> eliminar(String email, UUID itemId);
    List<ItemCompraDto> finalizar(String email, FinalizarCompraRequest request);
}
