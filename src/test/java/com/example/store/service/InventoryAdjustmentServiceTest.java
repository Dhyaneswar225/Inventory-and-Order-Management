package com.example.store.service;

import com.example.store.dto.InventoryAdjustmentRequest;
import com.example.store.entity.InventoryAdjustment;
import com.example.store.entity.Product;
import com.example.store.exception.InvalidInventoryAdjustmentException;
import com.example.store.exception.ResourceNotFoundException;
import com.example.store.repository.InventoryAdjustmentRepository;
import com.example.store.repository.ProductRepository;
import com.example.store.service.InventoryAdjustmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryAdjustmentServiceTest {
    @Mock ProductRepository products;
    @Mock InventoryAdjustmentRepository adjustments;
    @InjectMocks InventoryAdjustmentService service;

    @Test
    void adjustsStockAndWritesAuditRecord() {
        Product product = new Product("SKU-1", "Widget", new BigDecimal("10.00"), 5);
        when(products.findBySkuForUpdate("SKU-1")).thenReturn(Optional.of(product));
        when(adjustments.save(any(InventoryAdjustment.class))).thenAnswer(i -> i.getArgument(0));
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest();
        request.setQuantityDelta(3);
        request.setReason("Cycle count");
        InventoryAdjustment result = service.adjust(" SKU-1 ", request);
        assertEquals(8, product.getStock());
        assertEquals(5, result.getQuantityBefore());
        assertEquals(8, result.getQuantityAfter());
        assertEquals(3, result.getQuantityDelta());
        verify(adjustments).save(any(InventoryAdjustment.class));
    }

    @Test
    void rejectsAdjustmentThatWouldMakeStockNegative() {
        Product product = new Product("SKU-1", "Widget", new BigDecimal("10.00"), 2);
        when(products.findBySkuForUpdate("SKU-1")).thenReturn(Optional.of(product));
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest();
        request.setQuantityDelta(-3);
        request.setReason("Damaged goods");
        assertThrows(InvalidInventoryAdjustmentException.class, () -> service.adjust("SKU-1", request));
        assertEquals(2, product.getStock());
        verify(adjustments, never()).save(any());
    }

    @Test
    void rejectsZeroDelta() {
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest();
        request.setQuantityDelta(0);
        request.setReason("No change");
        assertThrows(InvalidInventoryAdjustmentException.class, () -> service.adjust("SKU-1", request));
        verifyNoInteractions(products, adjustments);
    }

    @Test
    void historyForUnknownSkuReturnsNotFound() {
        when(products.findBySku("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(com.example.store.exception.ResourceNotFoundException.class,
                () -> service.historyBySku("unknown", 0, 20));
        verify(adjustments, never()).findHistoryForSku(anyString(), any());
    }

    @Test
    void rejectsNegativePageNumber() {

        assertThrows(
                InvalidInventoryAdjustmentException.class,
                () -> service.historyBySku("SKU-1", -1, 20)
        );

        verifyNoInteractions(products, adjustments);
    }

    @Test
    void rejectsPageSizeAboveMaximum() {

        assertThrows(
                InvalidInventoryAdjustmentException.class,
                () -> service.historyBySku("SKU-1", 0, 101)
        );

        verifyNoInteractions(products, adjustments);
    }

    @Test
    void rejectsAdjustmentForNonexistentSku() {

        InventoryAdjustmentRequest request =
                new InventoryAdjustmentRequest();

        request.setQuantityDelta(1);
        request.setReason("Cycle count");

        when(products.findBySkuForUpdate("UNKNOWN"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.adjust("unknown", request)
        );

        verify(products).findBySkuForUpdate("UNKNOWN");
        verifyNoInteractions(adjustments);
    }

    @Test
    void rejectsAdjustmentWhenReasonIsBlank() {

        Product product = new Product(
                "SKU-1",
                "Widget",
                BigDecimal.ONE,
                2
        );

        when(products.findBySkuForUpdate("SKU-1"))
                .thenReturn(Optional.of(product));

        InventoryAdjustmentRequest request =
                new InventoryAdjustmentRequest();

        request.setQuantityDelta(1);
        request.setReason("   ");

        assertThrows(
                InvalidInventoryAdjustmentException.class,
                () -> service.adjust("SKU-1", request)
        );

        assertEquals(2, product.getStock());

        verify(products).findBySkuForUpdate("SKU-1");
        verifyNoInteractions(adjustments);
    }

    @Test
    void historyForKnownSkuReturnsEmptyPageAndNormalizesSku() {
        Product product = new Product("SKU-1", "Widget", BigDecimal.ONE, 2);
        when(products.findBySku("SKU-1")).thenReturn(Optional.of(product));
        when(adjustments.findHistoryForSku(eq("SKU-1"), any())).thenReturn(org.springframework.data.domain.Page.empty(org.springframework.data.domain.PageRequest.of(0,20)));
        var page = service.historyBySku(" sku-1 ", 0, 20);
        assertTrue(page.isEmpty()); assertEquals(0, page.getTotalElements());
        verify(adjustments).findHistoryForSku(eq("SKU-1"), any());
    }

    @Test
    void rejectsIntegerOverflow() {
        Product product = new Product("SKU-1", "Widget", BigDecimal.ONE, Integer.MAX_VALUE);
        when(products.findBySkuForUpdate("SKU-1")).thenReturn(Optional.of(product));
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest(); request.setQuantityDelta(1); request.setReason("overflow");
        assertThrows(InvalidInventoryAdjustmentException.class, () -> service.adjust("SKU-1", request));
        assertEquals(Integer.MAX_VALUE, product.getStock()); verify(adjustments, never()).save(any());
    }

    @Test
    void rejectsPositiveAdjustmentAboveTenThousand() {

        InventoryAdjustmentRequest request =
                new InventoryAdjustmentRequest();

        request.setQuantityDelta(10001);
        request.setReason("positive bulk correction");

        assertThrows(
                InvalidInventoryAdjustmentException.class,
                () -> service.adjust("SKU-1", request)
        );

        verifyNoInteractions(products, adjustments);
    }

    @Test
    void rejectsNegativeAdjustmentAboveTenThousand() {

        InventoryAdjustmentRequest request =
                new InventoryAdjustmentRequest();

        request.setQuantityDelta(-10001);
        request.setReason("negative bulk correction");

        assertThrows(
                InvalidInventoryAdjustmentException.class,
                () -> service.adjust("SKU-1", request)
        );

        verifyNoInteractions(products, adjustments);
    }

    @Test
    void acceptsAdjustmentMagnitudeAtTenThousandBoundary() {
        Product product = new Product("SKU-1", "Widget", BigDecimal.ONE, 10000);
        when(products.findBySkuForUpdate("SKU-1")).thenReturn(Optional.of(product));
        when(adjustments.save(any(InventoryAdjustment.class))).thenAnswer(i -> i.getArgument(0));
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest();
        request.setQuantityDelta(-10000); request.setReason("boundary correction");
        InventoryAdjustment result = service.adjust("SKU-1", request);
        assertEquals(0, result.getQuantityAfter());
    }

    @Test
    void rejectsIntegerMinimumAdjustmentWithoutOverflow() {
        InventoryAdjustmentRequest request = new InventoryAdjustmentRequest();
        request.setQuantityDelta(Integer.MIN_VALUE); request.setReason("invalid extreme");
        assertThrows(InvalidInventoryAdjustmentException.class, () -> service.adjust("SKU-1", request));
        verifyNoInteractions(products, adjustments);
    }

}
