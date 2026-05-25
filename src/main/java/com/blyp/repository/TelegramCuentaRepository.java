package com.blyp.repository;

import com.blyp.model.TelegramCuenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TelegramCuentaRepository extends JpaRepository<TelegramCuenta, UUID> {
    Optional<TelegramCuenta> findByChatId(String chatId);
    Optional<TelegramCuenta> findByUsuarioId(UUID usuarioId);
    boolean existsByUsuarioId(UUID usuarioId);
}
