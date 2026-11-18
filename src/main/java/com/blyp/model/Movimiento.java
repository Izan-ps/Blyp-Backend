package com.blyp.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Registro de cada entrada o salida de un alimento de la despensa.
 * Guarda el nombre además del id del producto para que el historial
 * siga siendo legible aunque el producto se borre.
 */
@Entity
@Table(name = "movimiento", indexes = @Index(name = "idx_movimiento_usuario_fecha", columnList = "usuario_id, fecha"))
public class Movimiento {

    public enum Tipo { ENTRADA, SALIDA, AJUSTE }

    public enum Origen { MANUAL, CODIGO, TICKET, COMPRA, AJUSTE }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "producto_id")
    private UUID productoId;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Tipo tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Origen origen;

    /** Siempre positiva; el signo lo da {@link #tipo}. En un AJUSTE puede ser negativa. */
    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal cantidad;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @PrePersist
    protected void alCrear() {
        if (fecha == null) fecha = LocalDateTime.now();
    }

    public static Movimiento de(Usuario usuario, ProductoNevera producto, Tipo tipo, Origen origen, BigDecimal cantidad) {
        Movimiento m = new Movimiento();
        m.usuario = usuario;
        m.productoId = producto.getId();
        m.nombre = producto.getNombre();
        m.tipo = tipo;
        m.origen = origen;
        m.cantidad = cantidad;
        return m;
    }

    public UUID getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public UUID getProductoId() { return productoId; }
    public String getNombre() { return nombre; }
    public Tipo getTipo() { return tipo; }
    public Origen getOrigen() { return origen; }
    public BigDecimal getCantidad() { return cantidad; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
}
