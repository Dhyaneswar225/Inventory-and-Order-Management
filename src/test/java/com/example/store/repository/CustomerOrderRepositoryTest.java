
package com.example.store.repository;

import com.example.store.entity.CustomerOrder;
import com.example.store.entity.OrderItem;
import com.example.store.entity.Product;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import javax.persistence.LockModeType;

import java.lang.reflect.Method;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class CustomerOrderRepositoryTest {

    @Autowired
    private CustomerOrderRepository orders;

    @Autowired
    private ProductRepository products;

    @Autowired
    private TestEntityManager entityManager;

    // 1. Fetch order with multiple items and associated products

    @Test
    void fetchesOrderWithMultipleItemsAndAssociatedProducts() {

        Product keyboard = products.saveAndFlush(
                new Product("SKU-O1", "Keyboard",
                        new BigDecimal("25.00"), 4)
        );

        Product mouse = products.saveAndFlush(
                new Product("SKU-O2", "Mouse",
                        new BigDecimal("15.00"), 5)
        );

        CustomerOrder order = new CustomerOrder(
                "repo@example.com",
                new BigDecimal("55.00")
        );

        order.addItem(new OrderItem(keyboard, 1));
        order.addItem(new OrderItem(mouse, 2));

        CustomerOrder saved = orders.saveAndFlush(order);

        entityManager.clear();

        CustomerOrder fetched = orders.findWithItemsById(saved.getId())
                .orElseThrow(AssertionError::new);

        assertTrue(
                Hibernate.isInitialized(fetched.getItems()),
                "Order items should be fetched"
        );

        assertEquals(2, fetched.getItems().size());

        for (OrderItem item : fetched.getItems()) {
            assertNotNull(item.getProduct());

            assertTrue(
                    Hibernate.isInitialized(item.getProduct()),
                    "Associated product should be fetched"
            );
        }
    }

    // 2. Return order with an empty items collection

    @Test
    void returnsOrderWithEmptyItemsCollection() {

        CustomerOrder order = new CustomerOrder(
                "empty@example.com",
                BigDecimal.ZERO
        );

        CustomerOrder saved = orders.saveAndFlush(order);

        entityManager.clear();

        CustomerOrder fetched = orders.findWithItemsById(saved.getId())
                .orElseThrow(AssertionError::new);

        assertNotNull(fetched.getItems());

        assertTrue(
                Hibernate.isInitialized(fetched.getItems()),
                "Empty order items collection should be fetched"
        );

        assertTrue(fetched.getItems().isEmpty());
    }

    // 3. Return empty when order does not exist

    @Test
    void returnsEmptyWhenOrderDoesNotExist() {

        CustomerOrder existingOrder = new CustomerOrder(
                "existing@example.com",
                new BigDecimal("100.00")
        );

        orders.saveAndFlush(existingOrder);

        entityManager.clear();

        assertTrue(
                orders.findWithItemsById(-1L).isEmpty(),
                "Should not return an order for a nonexistent ID"
        );
    }

    // 4. Verify locked order lookup by exact ID

    @Test
    void findsOnlyTheRequestedOrderWhenLocked() {

        CustomerOrder firstOrder = new CustomerOrder(
                "first-lock@example.com",
                new BigDecimal("50.00")
        );

        CustomerOrder secondOrder = new CustomerOrder(
                "second-lock@example.com",
                new BigDecimal("75.00")
        );

        CustomerOrder savedFirst = orders.saveAndFlush(firstOrder);
        CustomerOrder savedSecond = orders.saveAndFlush(secondOrder);

        entityManager.clear();

        CustomerOrder fetched = orders.findByIdForUpdate(savedSecond.getId())
                .orElseThrow(AssertionError::new);

        assertEquals(
                savedSecond.getId(),
                fetched.getId(),
                "Should return only the order matching the supplied ID"
        );

        assertNotEquals(
                savedFirst.getId(),
                fetched.getId()
        );

        assertTrue(
                orders.findByIdForUpdate(-1L).isEmpty(),
                "Should return empty when the requested order does not exist"
        );
    }

    @Test
    void returnsExistingOrderWithEmptyItemsWhenLocked() {

        CustomerOrder order = new CustomerOrder(
                "locked-empty@example.com",
                BigDecimal.ZERO
        );

        CustomerOrder saved = orders.saveAndFlush(order);

        entityManager.clear();

        CustomerOrder fetched = orders.findByIdForUpdate(saved.getId())
                .orElseThrow(AssertionError::new);

        assertNotNull(fetched);
        assertEquals(saved.getId(), fetched.getId());
        assertNotNull(fetched.getItems());
        assertTrue(fetched.getItems().isEmpty());
    }
}
