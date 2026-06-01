package com.blyp.repository;

import com.blyp.model.RecurrenciaLista;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecurrenciaListaRepository extends JpaRepository<RecurrenciaLista, UUID> {
    List<RecurrenciaLista> findByUsuarioId(UUID usuarioId);
}
