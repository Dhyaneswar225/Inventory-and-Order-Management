package com.example.store.dto;

import com.example.store.entity.InventoryAdjustment;
import java.time.LocalDateTime;

public class InventoryAdjustmentResponse {
    private Long id;
    private Long productId;
    private String sku;
    private int quantityDelta;
    private int quantityBefore;
    private int quantityAfter;
    private String reason;
    private Long orderId;
    private LocalDateTime createdAt;

    public static InventoryAdjustmentResponse from(InventoryAdjustment a) {
        InventoryAdjustmentResponse r = new InventoryAdjustmentResponse();
        r.id = a.getId(); r.productId = a.getProduct().getId(); r.sku = a.getSku();
        r.quantityDelta = a.getQuantityDelta(); r.quantityBefore = a.getQuantityBefore();
        r.quantityAfter = a.getQuantityAfter(); r.reason = a.getReason();
        r.orderId = a.getOrderId(); r.createdAt = a.getCreatedAt();
        return r;
    }
    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getSku() { return sku; }
    public int getQuantityDelta() { return quantityDelta; }
    public int getQuantityBefore() { return quantityBefore; }
    public int getQuantityAfter() { return quantityAfter; }
    public String getReason() { return reason; }
    public Long getOrderId() { return orderId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
