package com.blyp.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "producto_nevera")
public class ProductoNevera {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nevera_id", nullable = false)
    private Nevera nevera;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal cantidad = BigDecimal.ONE;

    @Column(length = 100)
    private String categoria;

    @Column(name = "codigo_barras", length = 50)
    private String codigoBarras;

    @Column(name = "stock_minimo")
    private Integer stockMinimo;

    @Column(name = "precio_unidad", precision = 10, scale = 4)
    private BigDecimal precioUnidad;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Nevera getNevera() { return nevera; }
    public void setNevera(Nevera nevera) { this.nevera = nevera; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String codigoBarras) { this.codigoBarras = codigoBarras; }

    public Integer getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(Integer stockMinimo) { this.stockMinimo = stockMinimo; }

    public BigDecimal getPrecioUnidad() { return precioUnidad; }
    public void setPrecioUnidad(BigDecimal precioUnidad) { this.precioUnidad = precioUnidad; }
}
