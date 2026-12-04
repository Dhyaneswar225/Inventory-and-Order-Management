
package com.example.store.repository;

import com.example.store.entity.Product;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import javax.persistence.LockModeType;
import java.lang.reflect.Method;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class ProductRepositoryTest {

    @Autowired
    ProductRepository products;

    @Test
    void returnsTrueWhenSkuExists() {
        products.saveAndFlush(
                new Product("SKU-P1", "Product One",
                        new BigDecimal("2.50"), 8)
        );

        assertTrue(products.existsBySku("SKU-P1"));

        // The eligible product must also be returned by the locking query.
        assertTrue(products.findBySkuForUpdate("SKU-P1").isPresent());
    }

    @Test
    void returnsFalseWhenSkuDoesNotExist() {
        products.saveAndFlush(
                new Product("SKU-EXISTING", "Existing Product",
                        BigDecimal.ONE, 5)
        );

        assertTrue(products.findBySkuForUpdate("SKU-EXISTING").isPresent());

        assertFalse(products.existsBySku("MISSING"));
        assertTrue(products.findBySkuForUpdate("MISSING").isEmpty());
    }

    @Test
    void findsProductBySku() {
        Product saved = products.saveAndFlush(
                new Product("SKU-P2", "Product Two",
                        new BigDecimal("5.00"), 10)
        );

        Product found = products.findBySku("SKU-P2")
                .orElseThrow(AssertionError::new);

        assertEquals(saved.getId(), found.getId());
        assertEquals("Product Two", found.getName());
        assertEquals(10, found.getStock());

        assertTrue(products.findBySkuForUpdate("SKU-P2").isPresent());
    }

    @Test
    void findsProductBySkuUsingPessimisticLockQuery() {
        Product saved = products.saveAndFlush(
                new Product("SKU-P3", "Product Three",
                        new BigDecimal("8.00"), 12)
        );

        Product found = products.findBySkuForUpdate("SKU-P3")
                .orElseThrow(AssertionError::new);

        assertEquals(saved.getId(), found.getId());
        assertEquals("SKU-P3", found.getSku());
    }

    @Test
    void findsProductUsingCaseInsensitiveSkuMatching() {
        Product saved = products.saveAndFlush(
                new Product("SKU-CASE", "Case Product",
                        BigDecimal.ONE, 5)
        );

        Product found = products.findBySkuForUpdate("sku-case")
                .orElseThrow(AssertionError::new);

        assertEquals(saved.getId(), found.getId());
    }

    @Test
    void returnsProductWhenStockIsZero() {
        Product saved = products.saveAndFlush(
                new Product("SKU-ZERO", "Zero Stock Product",
                        BigDecimal.ONE, 0)
        );

        Product found = products.findBySkuForUpdate("SKU-ZERO")
                .orElseThrow(AssertionError::new);

        assertEquals(saved.getId(), found.getId());
        assertEquals(0, found.getStock());
    }



    @Test
    void returnsEmptyWhenLockedSkuDoesNotExist() {
        products.saveAndFlush(
                new Product("SKU-VALID", "Valid Product",
                        BigDecimal.ONE, 10)
        );

        assertTrue(products.findBySkuForUpdate("SKU-VALID").isPresent());

        assertTrue(products.findBySkuForUpdate("MISSING").isEmpty());
    }

    @Test
    void returnsProductsUsingPagination() {
        products.saveAndFlush(
                new Product("SKU-P4", "Four", BigDecimal.ONE, 1)
        );

        products.saveAndFlush(
                new Product("SKU-P5", "Five", BigDecimal.ONE, 2)
        );

        Page<Product> page = products.findAll(PageRequest.of(0, 1));

        assertEquals(1, page.getContent().size());
        assertEquals(2, page.getTotalElements());
        assertEquals(0, page.getNumber());
        assertEquals(1, page.getSize());

        // Verify the custom locking query returns an eligible product.
        assertTrue(products.findBySkuForUpdate("SKU-P4").isPresent());
    }

}
