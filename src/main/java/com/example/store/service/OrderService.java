package com.example.store.service;

import com.example.store.dto.CreateOrderRequest;
import com.example.store.entity.*;
import com.example.store.exception.*;
import com.example.store.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service
public class OrderService {
    private final ProductRepository products;
    private final CustomerOrderRepository orders;
    private final InventoryAdjustmentRepository adjustments;

    public OrderService(ProductRepository products, CustomerOrderRepository orders,
                        InventoryAdjustmentRepository adjustments) {
        this.products = products;
        this.orders = orders;
        this.adjustments = adjustments;
    }

    @Transactional
    public CustomerOrder place(CreateOrderRequest request) {
        Map<String, Integer> quantities = new TreeMap<>();
        for (CreateOrderRequest.OrderLineRequest line : request.getItems()) {
            String sku = line.getSku().trim().toUpperCase(Locale.ROOT);
            try {
                quantities.merge(sku, line.getQuantity(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new InvalidInventoryAdjustmentException("Combined quantity exceeds the supported range for SKU " + sku + ".");
            }
        }

        int maxDistinctSkus = 20;
        if (quantities.size() > maxDistinctSkus) {
            throw new InvalidInventoryAdjustmentException(
                    "An order cannot contain more than " + maxDistinctSkus + " distinct SKUs.");
        }

        Map<String, Product> locked = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            Product product = products.findBySkuForUpdate(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("Product SKU " + entry.getKey() + " was not found."));
            if (product.getStock() < entry.getValue()) {
                throw new InsufficientStockException("Insufficient stock for SKU " + product.getSku()
                        + ". Available: " + product.getStock() + ", requested: " + entry.getValue() + ".");
            }
            locked.put(entry.getKey(), product);
        }

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            Product product = locked.get(entry.getKey());
            int quantity = entry.getValue();
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
            orderItems.add(new OrderItem(product, quantity));
        }

        CustomerOrder order = new CustomerOrder(request.getCustomerEmail().trim(), total);
        orderItems.forEach(order::addItem);
        CustomerOrder persisted = orders.save(order);

        List<InventoryAdjustment> audit = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            Product product = locked.get(entry.getKey());
            int before = product.getStock();
            int quantity = entry.getValue();
            int after = before - quantity;
            product.setStock(after);
            audit.add(new InventoryAdjustment(product, -quantity, before, after,
                    "ORDER_PLACED", persisted.getId()));
        }
        adjustments.saveAll(audit);
        return persisted;
    }

    @Transactional(readOnly = true)
    public CustomerOrder get(Long id) {
        return orders.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + id + " was not found."));
    }

    @Transactional
    public CustomerOrder cancel(Long id) {
        CustomerOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + id + " was not found."));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new OrderConflictException("Order " + id + " has already been cancelled.");
        }

        List<OrderItem> items = new ArrayList<>(order.getItems());
        items.sort(Comparator.comparing(OrderItem::getSku));
        List<InventoryAdjustment> audit = new ArrayList<>();
        for (OrderItem item : items) {
            Product product = products.findBySkuForUpdate(item.getSku())
                    .orElseThrow(() -> new ResourceNotFoundException("Product SKU " + item.getSku() + " was not found."));
            int before = product.getStock();
            int after;
            try {
                after = Math.addExact(before, item.getQuantity());
            } catch (ArithmeticException ex) {
                throw new OrderConflictException("Cancelling order would exceed the maximum stock for SKU " + item.getSku() + ".");
            }
            product.setStock(after);
            audit.add(new InventoryAdjustment(product, item.getQuantity(), before, after,
                    "ORDER_CANCELLED", order.getId()));
        }
        order.cancel();
        adjustments.saveAll(audit);
        return order;
    }
}
