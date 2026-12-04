package com.example.store.controller;

import com.example.store.dto.InventoryAdjustmentRequest;
import com.example.store.dto.InventoryAdjustmentResponse;
import com.example.store.dto.PageResponse;
import com.example.store.service.InventoryAdjustmentService;
import com.example.store.entity.InventoryAdjustment;
import javax.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventory")
public class InventoryAdjustmentController {
    private final InventoryAdjustmentService service;
    public InventoryAdjustmentController(InventoryAdjustmentService service) { this.service = service; }

    @PostMapping("/{sku}/adjustments")
    public ResponseEntity<InventoryAdjustmentResponse> adjust(
            @PathVariable String sku, @Valid @RequestBody InventoryAdjustmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(InventoryAdjustmentResponse.from(service.adjust(sku, request)));
    }
    @GetMapping("/{sku}/adjustments")
    public PageResponse<InventoryAdjustmentResponse> history(@PathVariable String sku,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<InventoryAdjustment> result = service.historyBySku(sku, page, size);
        return PageResponse.from(result, InventoryAdjustmentResponse::from);
    }
}
