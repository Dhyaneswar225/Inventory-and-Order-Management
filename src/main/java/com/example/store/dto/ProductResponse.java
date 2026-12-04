package com.example.store.dto;

import com.example.store.entity.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Stable API representation of a product. */
public class ProductResponse {
    private Long id;
    private String sku;
    private String name;
    private BigDecimal price;
    private int stock;
    private LocalDateTime createdAt;

    public static ProductResponse from(Product product) {
        ProductResponse response = new ProductResponse();
        response.id = product.getId(); response.sku = product.getSku();
        response.name = product.getName(); response.price = product.getPrice();
        response.stock = product.getStock(); response.createdAt = product.getCreatedAt();
        return response;
    }
    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
