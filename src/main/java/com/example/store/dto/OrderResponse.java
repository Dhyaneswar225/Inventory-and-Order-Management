package com.example.store.dto;

import com.example.store.entity.CustomerOrder;
import com.example.store.entity.OrderItem;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
//The result returned after an order is processed.
public class OrderResponse {
    private Long id;
    private String customerEmail;
    private BigDecimal total;
    private LocalDateTime createdAt;
    private String status;
    private List<Item> items;

    public static OrderResponse from(CustomerOrder order) {
        OrderResponse response = new OrderResponse();
        response.id = order.getId();
        response.customerEmail = order.getCustomerEmail();
        response.total = order.getTotal();
        response.createdAt = order.getCreatedAt();
        response.status = order.getStatus().name();
        response.items = order.getItems().stream().map(Item::from).collect(Collectors.toList());
        return response;
    }

    public Long getId() { return id; }
    public String getCustomerEmail() { return customerEmail; }
    public BigDecimal getTotal() { return total; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getStatus() { return status; }
    public List<Item> getItems() { return items; }

    //Defines the details returned for each purchased product
    public static class Item {
        private String sku;
        private String productName;
        private int quantity;
        private BigDecimal unitPrice;
        private BigDecimal lineTotal;

        static Item from(OrderItem item) {
            Item dto = new Item();
            dto.sku = item.getSku();
            dto.productName = item.getProductName();
            dto.quantity = item.getQuantity();
            dto.unitPrice = item.getUnitPrice();
            dto.lineTotal = item.getLineTotal();
            return dto;
        }
        public String getSku() { return sku; }
        public String getProductName() { return productName; }
        public int getQuantity() { return quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public BigDecimal getLineTotal() { return lineTotal; }
    }
}
