package com.example.store.controller;

import com.example.store.dto.InventoryAdjustmentRequest;
import com.example.store.entity.InventoryAdjustment;
import com.example.store.entity.Product;
import com.example.store.service.InventoryAdjustmentService;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryAdjustmentControllerTest {

    @Test
    void adjustDelegatesAndReturns201() {

        InventoryAdjustmentService service =
                mock(InventoryAdjustmentService.class);

        Product product = new Product(
                "SKU", "Widget", BigDecimal.ONE, 2
        );

        when(service.adjust(eq("SKU"), any()))
                .thenReturn(new InventoryAdjustment(
                        product, 1, 1, 2, "count", null
                ));

        InventoryAdjustmentRequest request =
                new InventoryAdjustmentRequest();

        request.setQuantityDelta(1);
        request.setReason("count");

        var response =
                new InventoryAdjustmentController(service)
                        .adjust("SKU", request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().getQuantityAfter());

        verify(service).adjust("SKU", request);
    }

    @Test
    void historyDelegatesAndUsesSharedPageEnvelope() {

        InventoryAdjustmentService service =
                mock(InventoryAdjustmentService.class);

        Product product = new Product(
                "SKU", "Widget", BigDecimal.ONE, 2
        );

        InventoryAdjustment item =
                new InventoryAdjustment(
                        product, 1, 1, 2, "count", null
                );

        when(service.historyBySku("SKU", 0, 20))
                .thenReturn(new PageImpl<>(
                        Collections.singletonList(item),
                        PageRequest.of(0, 20),
                        1
                ));

        var result =
                new InventoryAdjustmentController(service)
                        .history("SKU", 0, 20);

        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getItems().size());
        assertEquals("SKU", result.getItems().get(0).getSku());

        verify(service).historyBySku("SKU", 0, 20);
    }
}