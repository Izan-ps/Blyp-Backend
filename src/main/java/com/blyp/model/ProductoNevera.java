package com.blyp.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Producto de la despensa del usuario. La tabla conserva su nombre histórico
 * ({@code producto_nevera}) para no perder datos en producción.
 *
 * <p>La lista de la compra automática se calcula a partir de {@link #stockMinimo}
 * y {@link #stockIdeal}: cuando la cantidad baja hasta el mínimo, el producto
 * entra en la lista con lo que falta para llegar al ideal.</p>
 */
@Entity
@Table(name = "producto_nevera")
public class ProductoNevera {

    /**
     * Mínimo que se usa cuando el usuario no ha fijado ninguno: el producto
     * entra en la lista cuando se acaba. Así lo que se compra una vez no
     * vuelve a la lista nada más entrar en la despensa.
     */
    public static final int MINIMO_POR_DEFECTO = 0;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nevera_id", nullable = false)
    private Nevera nevera;

    @Column(nullable = false, length = 255)
    private String nombre;

    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal cantidad = BigDecimal.ZERO;

    @Column(length = 100)
    private String categoria;

    /** Unidad de medida libre: "ud", "kg", "l", "paquete"… */
    @Column(length = 20)
    private String unidad;

    @Column(name = "codigo_barras", length = 50)
    private String codigoBarras;

    @Column(name = "stock_minimo")
    private Integer stockMinimo;

    @Column(name = "stock_ideal")
    private Integer stockIdeal;

    /** Si es {@code false}, el producto nunca entra solo en la lista de la compra. */
    @Column(name = "auto_compra")
    private Boolean autoCompra = Boolean.TRUE;

    @Column(name = "precio_unidad", precision = 10, scale = 4)
    private BigDecimal precioUnidad;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;

    @PrePersist
    @PreUpdate
    protected void tocar() {
        actualizadoEn = LocalDateTime.now();
    }

    /** Mínimo efectivo (el fijado o el de por defecto). */
    public int minimoEfectivo() {
        return stockMinimo != null ? stockMinimo : MINIMO_POR_DEFECTO;
    }

    /** Cantidad objetivo tras comprar: el ideal si existe y es mayor que el mínimo; si no, mínimo + 1. */
    public int idealEfectivo() {
        int minimo = minimoEfectivo();
        return (stockIdeal != null && stockIdeal > minimo) ? stockIdeal : minimo + 1;
    }

    public boolean participaEnCompraAutomatica() {
        return autoCompra == null || autoCompra;
    }

    /** {@code true} si la cantidad actual ha llegado al mínimo y el producto sigue la compra automática. */
    public boolean necesitaReponer() {
        return participaEnCompraAutomatica()
                && cantidad.compareTo(BigDecimal.valueOf(minimoEfectivo())) <= 0;
    }

    /** Unidades que faltan para llegar al ideal (siempre ≥ 1). */
    public BigDecimal cantidadAReponer() {
        BigDecimal falta = BigDecimal.valueOf(idealEfectivo()).subtract(cantidad);
        BigDecimal redondeado = falta.setScale(0, java.math.RoundingMode.CEILING);
        return redondeado.compareTo(BigDecimal.ONE) < 0 ? BigDecimal.ONE : redondeado;
    }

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
    public String getUnidad() { return unidad; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String codigoBarras) { this.codigoBarras = codigoBarras; }
    public Integer getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(Integer stockMinimo) { this.stockMinimo = stockMinimo; }
    public Integer getStockIdeal() { return stockIdeal; }
    public void setStockIdeal(Integer stockIdeal) { this.stockIdeal = stockIdeal; }
    public Boolean getAutoCompra() { return autoCompra; }
    public void setAutoCompra(Boolean autoCompra) { this.autoCompra = autoCompra; }
    public BigDecimal getPrecioUnidad() { return precioUnidad; }
    public void setPrecioUnidad(BigDecimal precioUnidad) { this.precioUnidad = precioUnidad; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
}
