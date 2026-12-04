package com.example.store.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory_adjustments", indexes = {
    @Index(name = "idx_inventory_adjustments_product_id", columnList = "product_id"),
    @Index(name = "idx_inventory_adjustments_order_id", columnList = "order_id")
})
public class InventoryAdjustment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "sku", nullable = false, length = 64)
    private String sku;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "quantity_before", nullable = false)
    private int quantityBefore;

    @Column(name = "quantity_after", nullable = false)
    private int quantityAfter;

    @Column(name = "reason", nullable = false, length = 250)
    private String reason;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected InventoryAdjustment() {}

    public InventoryAdjustment(Product product, int quantityDelta, int quantityBefore,
                               int quantityAfter, String reason, Long orderId) {
        this.product = product;
        this.sku = product.getSku();
        this.quantityDelta = quantityDelta;
        this.quantityBefore = quantityBefore;
        this.quantityAfter = quantityAfter;
        this.reason = reason;
        this.orderId = orderId;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    void prePersist() { if (createdAt == null) createdAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public String getSku() { return sku; }
    public int getQuantityDelta() { return quantityDelta; }
    public int getQuantityBefore() { return quantityBefore; }
    public int getQuantityAfter() { return quantityAfter; }
    public String getReason() { return reason; }
    public Long getOrderId() { return orderId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
