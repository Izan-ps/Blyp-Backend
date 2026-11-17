package com.blyp.repository;

import com.blyp.model.Movimiento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface MovimientoRepository extends JpaRepository<Movimiento, UUID> {

    @Query("SELECT m FROM Movimiento m WHERE m.usuario.id = :usuarioId AND m.fecha >= :desde " +
           "AND (:tipo IS NULL OR m.tipo = :tipo) ORDER BY m.fecha DESC")
    List<Movimiento> buscar(UUID usuarioId, LocalDateTime desde, Movimiento.Tipo tipo, Pageable pagina);

    @Query("SELECT COUNT(m) FROM Movimiento m WHERE m.usuario.id = :usuarioId AND m.tipo = :tipo AND m.fecha >= :desde")
    long contar(UUID usuarioId, Movimiento.Tipo tipo, LocalDateTime desde);

    /** Productos que más salen: [nombre, suma de cantidades], de mayor a menor. */
    @Query("SELECT m.nombre, SUM(m.cantidad) FROM Movimiento m WHERE m.usuario.id = :usuarioId " +
           "AND m.tipo = com.blyp.model.Movimiento.Tipo.SALIDA AND m.fecha >= :desde " +
           "GROUP BY m.nombre ORDER BY SUM(m.cantidad) DESC")
    List<Object[]> masConsumidos(UUID usuarioId, LocalDateTime desde, Pageable pagina);

    @Query("SELECT MAX(m.fecha) FROM Movimiento m WHERE m.usuario.id = :usuarioId AND m.origen = :origen")
    LocalDateTime ultimaFecha(UUID usuarioId, Movimiento.Origen origen);

    @Modifying
    @Query("DELETE FROM Movimiento m WHERE m.usuario.id = :usuarioId")
    void borrarDeUsuario(UUID usuarioId);
}
