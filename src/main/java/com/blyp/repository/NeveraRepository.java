package com.blyp.repository;

import com.blyp.model.Nevera;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NeveraRepository extends JpaRepository<Nevera, UUID> {
    Optional<Nevera> findByUsuarioId(UUID usuarioId);

    /** Bloquea la fila de la despensa hasta el final de la transacción (SELECT … FOR UPDATE). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT n FROM Nevera n WHERE n.id = :id")
    Optional<Nevera> bloquear(@Param("id") UUID id);
}
