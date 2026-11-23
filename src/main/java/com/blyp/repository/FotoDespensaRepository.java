package com.blyp.repository;

import com.blyp.model.FotoDespensa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface FotoDespensaRepository extends JpaRepository<FotoDespensa, UUID> {
    /** Fotos guardadas desde {@code desde} (incluido), de la más antigua a la más nueva. */
    List<FotoDespensa> findByUsuarioIdAndFechaGreaterThanEqualOrderByFechaAsc(UUID usuarioId, LocalDate desde);

    @Modifying
    @Query("DELETE FROM FotoDespensa f WHERE f.usuarioId = :usuarioId")
    void borrarDeUsuario(UUID usuarioId);
}
