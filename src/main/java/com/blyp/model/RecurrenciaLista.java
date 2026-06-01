package com.blyp.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "recurrencia_lista")
public class RecurrenciaLista {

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

    @Column(name = "cada_dias", nullable = false)
    private int cadaDias;

    @Column(name = "ultimo_añadido")
    private LocalDate ultimoAñadido;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }

    public int getCadaDias() { return cadaDias; }
    public void setCadaDias(int cadaDias) { this.cadaDias = cadaDias; }

    public LocalDate getUltimoAñadido() { return ultimoAñadido; }
    public void setUltimoAñadido(LocalDate ultimoAñadido) { this.ultimoAñadido = ultimoAñadido; }
}
