package com.example.store.controller;

import com.example.store.dto.CreateProductRequest;
import com.example.store.dto.PageResponse;
import com.example.store.dto.ProductResponse;
import com.example.store.service.ProductService;
import com.example.store.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService service;
    public ProductController(ProductService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(service.create(request)));
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id) { return ProductResponse.from(service.get(id)); }

    @GetMapping
    public PageResponse<ProductResponse> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        Page<Product> result = service.list(page, size);
        return PageResponse.from(result, ProductResponse::from);
    }
}
