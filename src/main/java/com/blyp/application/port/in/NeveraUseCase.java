package com.blyp.application.port.in;

import com.blyp.dto.ProductoNeveraDto;
import com.blyp.dto.ProductoRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NeveraUseCase {
    List<ProductoNeveraDto> listarProductos(String email);
    ProductoNeveraDto añadirProducto(String email, ProductoRequest request);
    ProductoNeveraDto editarProducto(String email, UUID productoId, ProductoRequest request);
    void eliminarProducto(String email, UUID productoId);
    Optional<ProductoNeveraDto> buscarPorCodigoBarras(String email, String codigo);
}
