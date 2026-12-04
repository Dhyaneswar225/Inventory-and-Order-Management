package com.example.store.dto;

import javax.validation.constraints.*;
import java.math.BigDecimal;

//what a store owner submits when creating a product.
public class CreateProductRequest {
    @NotBlank @Size(max = 64)
    private String sku;
    @NotBlank @Size(max = 160)
    private String name;
    @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2)
    private BigDecimal price;
    @Min(0)
    private int stock; //Initial stock is optional and defaults to zero

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
}
