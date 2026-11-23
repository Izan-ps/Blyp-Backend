package com.blyp.model;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Código de barras extra de un producto. Un mismo producto («Leche») puede tener muchos códigos
 * (cada marca o tamaño trae el suyo) y todos suman al mismo sitio. El primero sigue guardado en
 * {@link ProductoNevera#getCodigoBarras()}; los demás van aquí.
 */
@Entity
@Table(name = "codigo_producto",
        uniqueConstraints = @UniqueConstraint(name = "uk_codigo_producto_nevera_codigo", columnNames = {"nevera_id", "codigo"}),
        indexes = @Index(name = "idx_codigo_producto_producto", columnList = "producto_id"))
public class CodigoProducto {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "nevera_id", nullable = false)
    private UUID neveraId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private ProductoNevera producto;

    @Column(nullable = false, length = 50)
    private String codigo;

    public static CodigoProducto de(ProductoNevera producto, String codigo) {
        CodigoProducto c = new CodigoProducto();
        c.neveraId = producto.getNevera().getId();
        c.producto = producto;
        c.codigo = codigo;
        return c;
    }

    public UUID getId() { return id; }
    public UUID getNeveraId() { return neveraId; }
    public ProductoNevera getProducto() { return producto; }
    public String getCodigo() { return codigo; }
}
