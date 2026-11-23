package com.blyp.repository;

import com.blyp.model.CodigoProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface CodigoProductoRepository extends JpaRepository<CodigoProducto, UUID> {
    Optional<CodigoProducto> findFirstByNeveraIdAndCodigo(UUID neveraId, String codigo);

    @Modifying
    @Query("DELETE FROM CodigoProducto c WHERE c.producto.id = :productoId")
    void borrarDeProducto(UUID productoId);

    @Modifying
    @Query("DELETE FROM CodigoProducto c WHERE c.neveraId = :neveraId")
    void borrarDeNevera(UUID neveraId);
}
