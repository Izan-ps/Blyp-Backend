package com.blyp.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.UUID;

/** Cada vez que se guarda lo leído en una foto de la despensa. Sirve para el cupo anual. */
@Entity
@Table(name = "foto_despensa", indexes = @Index(name = "idx_foto_despensa_usuario_fecha", columnList = "usuario_id, fecha"))
public class FotoDespensa {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(nullable = false)
    private LocalDate fecha;

    public static FotoDespensa de(UUID usuarioId, LocalDate fecha) {
        FotoDespensa f = new FotoDespensa();
        f.usuarioId = usuarioId;
        f.fecha = fecha;
        return f;
    }

    public UUID getId() { return id; }
    public UUID getUsuarioId() { return usuarioId; }
    public LocalDate getFecha() { return fecha; }
}
