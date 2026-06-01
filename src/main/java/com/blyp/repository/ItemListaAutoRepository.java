package com.blyp.repository;

import com.blyp.model.ItemListaAuto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ItemListaAutoRepository extends JpaRepository<ItemListaAuto, UUID> {
    List<ItemListaAuto> findByUsuarioId(UUID usuarioId);
    void deleteByUsuarioId(UUID usuarioId);
}
