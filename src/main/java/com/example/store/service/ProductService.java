package com.example.store.service;

import com.example.store.dto.CreateProductRequest;
import com.example.store.entity.Product;
import com.example.store.exception.ResourceNotFoundException;
import com.example.store.exception.InvalidInventoryAdjustmentException;
import com.example.store.repository.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository products;

    public ProductService(ProductRepository products) { this.products = products; }

    @Transactional
    public Product create(CreateProductRequest request) {
        String sku = normalizeSku(request.getSku());
        if (products.existsBySku(sku)) {
            throw new DataIntegrityViolationException("Duplicate SKU");
        }
        return products.save(new Product(sku, request.getName().trim(), request.getPrice(), request.getStock()));
    }

    private String normalizeSku(String sku) { return sku.trim().toUpperCase(java.util.Locale.ROOT); }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product " + id + " was not found."));
    }

    @Transactional(readOnly = true)
    public Page<Product> list(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidInventoryAdjustmentException("page must be >= 0 and size must be between 1 and 100.");
        }
        return products.findAll(PageRequest.of(page, size, Sort.by("id").ascending()));
    }
}
