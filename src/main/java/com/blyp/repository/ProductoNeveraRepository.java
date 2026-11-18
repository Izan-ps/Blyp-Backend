package com.blyp.repository;

import com.blyp.model.ProductoNevera;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoNeveraRepository extends JpaRepository<ProductoNevera, UUID> {
    List<ProductoNevera> findByNeveraIdOrderByNombreAsc(UUID neveraId);
    Optional<ProductoNevera> findFirstByNeveraIdAndCodigoBarras(UUID neveraId, String codigoBarras);
    Optional<ProductoNevera> findFirstByNeveraIdAndNombreIgnoreCase(UUID neveraId, String nombre);
    Optional<ProductoNevera> findByIdAndNeveraId(UUID id, UUID neveraId);

    @Modifying
    @Query("DELETE FROM ProductoNevera p WHERE p.nevera.id = :neveraId")
    void borrarDeNevera(UUID neveraId);
}
