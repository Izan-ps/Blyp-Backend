package com.blyp.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "telegram_cuenta")
public class TelegramCuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "chat_id", nullable = false, unique = true)
    private String chatId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }

    public UUID getId()               { return id; }
    public void setId(UUID id)        { this.id = id; }

    public Usuario getUsuario()              { return usuario; }
    public void setUsuario(Usuario usuario)  { this.usuario = usuario; }

    public String getChatId()                { return chatId; }
    public void setChatId(String chatId)     { this.chatId = chatId; }

    public LocalDateTime getCreatedAt()      { return createdAt; }
}
