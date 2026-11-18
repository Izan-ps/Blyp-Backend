package com.blyp.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Artículo añadido a mano a la lista de la compra (lo que no sale solo del stock).
 * Usa la tabla histórica {@code item_lista_auto} para conservar los datos existentes.
 */
@Entity
@Table(name = "item_lista_auto")
public class ItemCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(nullable = false)
    private int cantidad = 1;

    @Column(name = "creado_en")
    private LocalDateTime creadoEn;

    @PrePersist
    protected void alCrear() {
        if (creadoEn == null) creadoEn = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
