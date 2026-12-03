package com.blyp.repository;

import com.blyp.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);
    Optional<Usuario> findByStripeSubscriptionId(String subscriptionId);
    Optional<Usuario> findByCodigoHogar(String codigoHogar);
    java.util.List<Usuario> findByHogarDe(UUID duenoId);
    long countByHogarDe(UUID duenoId);
    java.util.List<Usuario> findByVerificadoFalseAndCreatedAtBefore(java.time.LocalDateTime limite);
}
