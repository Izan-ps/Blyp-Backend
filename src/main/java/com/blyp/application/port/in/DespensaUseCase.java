package com.blyp.application.port.in;

import com.blyp.dto.*;

import java.util.List;
import java.util.UUID;

/** Inventario de alimentos: lo que hay, lo que entra y lo que sale. */
public interface DespensaUseCase {
    List<ProductoDto> listar(String email);
    List<ProductoDto> registrarEntrada(String email, EntradaRequest request);
    /** Igual, pero si {@code fotoDespensa} gasta una foto del cupo anual (y falla si no quedan). */
    List<ProductoDto> registrarEntrada(String email, EntradaRequest request, boolean fotoDespensa);
    List<ProductoDto> registrarSalida(String email, SalidaRequest request);
    ProductoDto editar(String email, UUID productoId, EditarProductoRequest request);
    void eliminar(String email, UUID productoId);
    CodigoBarrasDto buscarCodigo(String email, String codigo);
}
