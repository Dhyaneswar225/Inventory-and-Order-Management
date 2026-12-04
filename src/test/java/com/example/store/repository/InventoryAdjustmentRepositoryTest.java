
package com.example.store.repository;

import com.example.store.entity.InventoryAdjustment;
import com.example.store.entity.Product;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.Query;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class InventoryAdjustmentRepositoryTest {

    @Autowired
    ProductRepository products;

    @Autowired
    InventoryAdjustmentRepository adjustments;

    private static final LocalDateTime FIXED_TIMESTAMP =
            LocalDateTime.of(2026, 1, 1, 10, 0, 0);

    private Product createProduct(String sku) {
        return products.saveAndFlush(
                new Product(sku, "Widget", BigDecimal.ONE, 10)
        );
    }

    private InventoryAdjustment saveAdjustment(
            Product product,
            int delta,
            int before,
            int after,
            String reason
    ) {

        InventoryAdjustment adjustment = new InventoryAdjustment(
                product,
                delta,
                before,
                after,
                reason,
                null
        );

        ReflectionTestUtils.setField(
                adjustment,
                "createdAt",
                FIXED_TIMESTAMP
        );

        return adjustments.saveAndFlush(adjustment);
    }

    @Test
    void returnsInventoryHistoryInDescendingCreatedAtAndIdOrder() {

        Product product = createProduct("SKU-H1");

        saveAdjustment(product, 1, 4, 5, "first");
        saveAdjustment(product, -1, 5, 4, "second");
        saveAdjustment(product, 2, 4, 6, "third");

        Page<InventoryAdjustment> page =
                adjustments.findHistoryForSku(
                        "SKU-H1",
                        PageRequest.of(0, 10)
                );

        List<String> reasons = page.getContent()
                .stream()
                .map(InventoryAdjustment::getReason)
                .collect(Collectors.toList());

        assertEquals(
                Arrays.asList("third", "second", "first"),
                reasons
        );
    }

    @Test
    void returnsOnlyAdjustmentsForRequestedSku() {

        Product productA = createProduct("SKU-A");
        Product productB = createProduct("SKU-B");

        saveAdjustment(productA, 1, 10, 11, "A-first");
        saveAdjustment(productB, 2, 10, 12, "B-first");
        saveAdjustment(productA, 3, 11, 14, "A-second");
        saveAdjustment(productB, -1, 12, 11, "B-second");

        Page<InventoryAdjustment> page =
                adjustments.findHistoryForSku(
                        "SKU-A",
                        PageRequest.of(0, 10)
                );

        assertEquals(2, page.getTotalElements());

        List<String> reasons = page.getContent()
                .stream()
                .map(InventoryAdjustment::getReason)
                .collect(Collectors.toList());

        assertTrue(reasons.contains("A-first"));
        assertTrue(reasons.contains("A-second"));
        assertFalse(reasons.contains("B-first"));
        assertFalse(reasons.contains("B-second"));
    }

    @Test
    void returnsIndependentHistoryForMultipleProducts() {

        Product productA = createProduct("SKU-MULTI-A");
        Product productB = createProduct("SKU-MULTI-B");

        saveAdjustment(productA, 1, 5, 6, "Product A adjustment");
        saveAdjustment(productB, 2, 5, 7, "Product B adjustment");

        Page<InventoryAdjustment> historyA =
                adjustments.findHistoryForSku(
                        "SKU-MULTI-A",
                        PageRequest.of(0, 10)
                );

        Page<InventoryAdjustment> historyB =
                adjustments.findHistoryForSku(
                        "SKU-MULTI-B",
                        PageRequest.of(0, 10)
                );

        assertEquals(1, historyA.getTotalElements());
        assertEquals(1, historyB.getTotalElements());

        assertEquals(
                "Product A adjustment",
                historyA.getContent().get(0).getReason()
        );

        assertEquals(
                "Product B adjustment",
                historyB.getContent().get(0).getReason()
        );
    }

    @Test
    void findsHistoryUsingCaseInsensitiveSkuMatching() {

        Product product = createProduct("SKU-CASE-H");

        saveAdjustment(
                product, 1, 5, 6, "case-insensitive adjustment"
        );

        Page<InventoryAdjustment> page =
                adjustments.findHistoryForSku(
                        "sku-case-h",
                        PageRequest.of(0, 10)
                );

        assertEquals(1, page.getTotalElements());

        assertEquals(
                "case-insensitive adjustment",
                page.getContent().get(0).getReason()
        );
    }





    @Test
    void returnsInventoryHistoryUsingPagination() {

        Product product = createProduct("SKU-H2");

        saveAdjustment(product, 1, 4, 5, "first");
        saveAdjustment(product, 1, 5, 6, "second");
        saveAdjustment(product, 1, 6, 7, "third");

        Page<InventoryAdjustment> firstPage =
                adjustments.findHistoryForSku(
                        "SKU-H2",
                        PageRequest.of(0, 1)
                );

        Page<InventoryAdjustment> secondPage =
                adjustments.findHistoryForSku(
                        "SKU-H2",
                        PageRequest.of(1, 1)
                );

        assertEquals(3, firstPage.getTotalElements());
        assertEquals(3, firstPage.getTotalPages());

        assertEquals(1, firstPage.getContent().size());
        assertEquals(1, secondPage.getContent().size());

        assertEquals(
                "third",
                firstPage.getContent().get(0).getReason()
        );

        assertEquals(
                "second",
                secondPage.getContent().get(0).getReason()
        );
    }


    @Test
    void returnsEmptyHistoryWhenSkuDoesNotExist() {

        Product product = createProduct("SKU-H3");

        saveAdjustment(
                product, 1, 4, 5, "existing adjustment"
        );

        // Positive control: existing SKU must return its history
        Page<InventoryAdjustment> existingPage =
                adjustments.findHistoryForSku(
                        "SKU-H3",
                        PageRequest.of(0, 10)
                );

        assertEquals(1, existingPage.getTotalElements());

        assertEquals(
                "existing adjustment",
                existingPage.getContent().get(0).getReason()
        );

        // Unknown SKU must return an empty page
        Page<InventoryAdjustment> unknownPage =
                adjustments.findHistoryForSku(
                        "UNKNOWN-SKU",
                        PageRequest.of(0, 10)
                );

        assertNotNull(unknownPage);
        assertTrue(unknownPage.isEmpty());
        assertEquals(0, unknownPage.getTotalElements());
    }





}
