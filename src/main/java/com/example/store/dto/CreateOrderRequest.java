package com.example.store.dto;

import javax.validation.Valid;
import javax.validation.constraints.*;
import java.util.List;

public class CreateOrderRequest {
    @NotBlank @Email @Size(max = 254)
    private String customerEmail;

    @NotEmpty @Valid
    private List<OrderLineRequest> items;

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public List<OrderLineRequest> getItems() { return items; }
    public void setItems(List<OrderLineRequest> items) { this.items = items; }

    //Lets the customer request one or more products by SKU and quantity.
    public static class OrderLineRequest {
        @NotBlank @Size(max = 64)
        private String sku;
        @Min(1)
        private int quantity;

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }
}
