package com.blyp.dto;

import com.blyp.model.ProductoNevera;
import java.math.BigDecimal;
import java.util.UUID;

public class ProductoNeveraDto {

    private UUID id;
    private String nombre;
    private BigDecimal cantidad;
    private String categoria;
    private String codigoBarras;
    private Integer stockMinimo;
    private BigDecimal precioUnidad;

    public ProductoNeveraDto(UUID id, String nombre, BigDecimal cantidad, String categoria, String codigoBarras, Integer stockMinimo, BigDecimal precioUnidad) {
        this.id           = id;
        this.nombre       = nombre;
        this.cantidad     = cantidad;
        this.categoria    = categoria;
        this.codigoBarras = codigoBarras;
        this.stockMinimo  = stockMinimo;
        this.precioUnidad = precioUnidad;
    }

    public UUID getId()              { return id; }
    public String getNombre()        { return nombre; }
    public BigDecimal getCantidad()  { return cantidad; }
    public String getCategoria()     { return categoria; }
    public String getCodigoBarras()  { return codigoBarras; }
    public Integer getStockMinimo()  { return stockMinimo; }
    public BigDecimal getPrecioUnidad() { return precioUnidad; }

    public static ProductoNeveraDto desde(ProductoNevera p) {
        return new ProductoNeveraDto(
                p.getId(), p.getNombre(), p.getCantidad(),
                p.getCategoria(), p.getCodigoBarras(),
                p.getStockMinimo(), p.getPrecioUnidad()
        );
    }
}
