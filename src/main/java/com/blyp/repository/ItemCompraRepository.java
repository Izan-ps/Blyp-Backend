package com.blyp.repository;

import com.blyp.model.ItemCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItemCompraRepository extends JpaRepository<ItemCompra, UUID> {
    List<ItemCompra> findByUsuarioIdOrderByCreadoEnAsc(UUID usuarioId);
    Optional<ItemCompra> findByIdAndUsuarioId(UUID id, UUID usuarioId);
    Optional<ItemCompra> findFirstByUsuarioIdAndNombreIgnoreCase(UUID usuarioId, String nombre);

    @Modifying
    @Query("DELETE FROM ItemCompra i WHERE i.usuario.id = :usuarioId")
    void borrarDeUsuario(UUID usuarioId);
}
