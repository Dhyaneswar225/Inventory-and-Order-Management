package com.example.store.service;

import com.example.store.dto.InventoryAdjustmentRequest;
import com.example.store.entity.InventoryAdjustment;
import com.example.store.entity.Product;
import com.example.store.exception.InvalidInventoryAdjustmentException;
import com.example.store.exception.ResourceNotFoundException;
import com.example.store.repository.InventoryAdjustmentRepository;
import com.example.store.repository.ProductRepository;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class InventoryAdjustmentService {
    private final ProductRepository products;
    private final InventoryAdjustmentRepository adjustments;

    public InventoryAdjustmentService(ProductRepository products, InventoryAdjustmentRepository adjustments) {
        this.products = products;
        this.adjustments = adjustments;
    }

    @Transactional
    public InventoryAdjustment adjust(String sku, InventoryAdjustmentRequest request) {
        String normalizedSku = sku == null ? "" : sku.trim().toUpperCase(java.util.Locale.ROOT);
        if (request.getQuantityDelta() == null || request.getQuantityDelta() == 0) {
            throw new InvalidInventoryAdjustmentException("quantityDelta must be a non-zero integer.");
        }
        final int maxAdjustmentMagnitude = 10_000;
        long adjustmentMagnitude = Math.abs((long) request.getQuantityDelta());
        if (adjustmentMagnitude > maxAdjustmentMagnitude) {
            throw new InvalidInventoryAdjustmentException(
                    "A single inventory adjustment cannot exceed "
                            + maxAdjustmentMagnitude + " units in either direction.");
        }
        Product product = products.findBySkuForUpdate(normalizedSku)
                .orElseThrow(() -> new ResourceNotFoundException("Product SKU " + normalizedSku + " was not found."));
        int before = product.getStock();
        int after;
        try {
            after = Math.addExact(before, request.getQuantityDelta());
        } catch (ArithmeticException ex) {
            throw new InvalidInventoryAdjustmentException("Stock quantity is outside the supported range.");
        }
        if (after < 0) throw new InvalidInventoryAdjustmentException("Stock cannot be negative.");
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new InvalidInventoryAdjustmentException("A reason is required for inventory adjustments.");
        }
        product.setStock(after);
        return adjustments.save(new InventoryAdjustment(product, request.getQuantityDelta(), before,
                after, request.getReason().trim(), null));
    }

    @Transactional(readOnly = true)
    public Page<InventoryAdjustment> historyBySku(String sku, int page, int size) {
        validatePage(page, size);
        String normalizedSku = sku == null ? "" : sku.trim().toUpperCase(java.util.Locale.ROOT);
        products.findBySku(normalizedSku).orElseThrow(() ->
                new ResourceNotFoundException("Product SKU " + normalizedSku + " was not found."));
        return adjustments.findHistoryForSku(normalizedSku, PageRequest.of(page, size));
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            throw new InvalidInventoryAdjustmentException("page must be >= 0 and size must be between 1 and 100.");
    }
}
