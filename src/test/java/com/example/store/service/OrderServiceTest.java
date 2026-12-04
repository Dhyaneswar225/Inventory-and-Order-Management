
package com.example.store.service;

import com.example.store.dto.CreateOrderRequest;
import com.example.store.entity.Product;
import com.example.store.entity.CustomerOrder;
import com.example.store.entity.OrderItem;
import com.example.store.entity.OrderStatus;
import com.example.store.entity.InventoryAdjustment;
import com.example.store.exception.InsufficientStockException;
import com.example.store.exception.OrderConflictException;
import com.example.store.exception.ResourceNotFoundException;
import com.example.store.repository.CustomerOrderRepository;
import com.example.store.repository.InventoryAdjustmentRepository;
import com.example.store.repository.ProductRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    ProductRepository products;

    @Mock
    CustomerOrderRepository orders;

    @Mock
    InventoryAdjustmentRepository adjustments;

    @InjectMocks
    OrderService service;

    @Test
    void rejectsOrderWhenStockIsInsufficient() {

        Product product = new Product(
                "KB-100", "Keyboard",
                new BigDecimal("100.00"), 1
        );

        when(products.findBySkuForUpdate("KB-100"))
                .thenReturn(Optional.of(product));

        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("test@example.com");

        CreateOrderRequest.OrderLineRequest line =
                new CreateOrderRequest.OrderLineRequest();

        line.setSku("KB-100");
        line.setQuantity(2);

        request.setItems(Collections.singletonList(line));

        assertThrows(
                InsufficientStockException.class,
                () -> service.place(request)
        );

        verify(orders, never()).save(any());
        assertEquals(1, product.getStock());
    }

    @Test
    void missingSkuIsRejected() {

        when(products.findBySkuForUpdate("MISSING"))
                .thenReturn(Optional.empty());

        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("test@example.com");

        CreateOrderRequest.OrderLineRequest line =
                new CreateOrderRequest.OrderLineRequest();

        line.setSku("MISSING");
        line.setQuantity(1);

        request.setItems(Collections.singletonList(line));

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.place(request)
        );

        verify(orders, never()).save(any());
    }

    @Test
    void combinesDuplicateSkuLinesBeforeStockValidation() {

        Product product = new Product(
                "KB-100", "Keyboard",
                new BigDecimal("100.00"), 5
        );

        when(products.findBySkuForUpdate("KB-100"))
                .thenReturn(Optional.of(product));

        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("test@example.com");

        CreateOrderRequest.OrderLineRequest first =
                new CreateOrderRequest.OrderLineRequest();

        first.setSku("KB-100");
        first.setQuantity(2);

        CreateOrderRequest.OrderLineRequest second =
                new CreateOrderRequest.OrderLineRequest();

        second.setSku(" KB-100 ");
        second.setQuantity(2);

        request.setItems(Arrays.asList(first, second));

        when(orders.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CustomerOrder saved = service.place(request);

        assertEquals(new BigDecimal("400.00"), saved.getTotal());
        assertEquals(1, saved.getItems().size());
        assertEquals(1, product.getStock());

        verify(adjustments).saveAll(anyList());
    }

    @Test
    void cancelsOrderAndRestoresStock() {

        Product product = new Product(
                "KB-100", "Keyboard",
                new BigDecimal("100.00"), 3
        );

        CustomerOrder order = new CustomerOrder(
                "test@example.com",
                new BigDecimal("200.00")
        );

        ReflectionTestUtils.setField(order, "id", 1L);

        order.addItem(new OrderItem(product, 2));

        when(orders.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        when(products.findBySkuForUpdate("KB-100"))
                .thenReturn(Optional.of(product));

        CustomerOrder result = service.cancel(1L);

        assertEquals(5, product.getStock());
        assertEquals(OrderStatus.CANCELLED, result.getStatus());

        verify(adjustments).saveAll(anyList());
    }

    @Test
    void rejectsRepeatedCancellationWithoutRestoringStockAgain() {

        CustomerOrder order = new CustomerOrder(
                "test@example.com",
                new BigDecimal("200.00")
        );

        ReflectionTestUtils.setField(order, "id", 9L);
        order.cancel();

        when(orders.findByIdForUpdate(9L))
                .thenReturn(Optional.of(order));

        assertThrows(
                OrderConflictException.class,
                () -> service.cancel(9L)
        );

        verifyNoInteractions(products, adjustments);
    }

    @Test
    void placesMultiProductOrderCalculatesTotalAndPersistsLinkedAuditRecords() {

        Product keyboard = new Product(
                "KB-1", "Keyboard",
                new BigDecimal("10.00"), 8
        );

        Product mouse = new Product(
                "MS-1", "Mouse",
                new BigDecimal("5.00"), 6
        );

        when(products.findBySkuForUpdate("KB-1"))
                .thenReturn(Optional.of(keyboard));

        when(products.findBySkuForUpdate("MS-1"))
                .thenReturn(Optional.of(mouse));

        when(orders.save(any()))
                .thenAnswer(invocation -> {
                    CustomerOrder saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 77L);
                    return saved;
                });

        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("buyer@example.com");

        CreateOrderRequest.OrderLineRequest a =
                new CreateOrderRequest.OrderLineRequest();

        a.setSku("KB-1");
        a.setQuantity(2);

        CreateOrderRequest.OrderLineRequest b =
                new CreateOrderRequest.OrderLineRequest();

        b.setSku("MS-1");
        b.setQuantity(3);

        request.setItems(Arrays.asList(a, b));

        CustomerOrder result = service.place(request);

        assertEquals(new BigDecimal("35.00"), result.getTotal());
        assertEquals(2, result.getItems().size());

        assertEquals(6, keyboard.getStock());
        assertEquals(3, mouse.getStock());

        ArgumentCaptor<List> captor =
                ArgumentCaptor.forClass(List.class);

        verify(adjustments).saveAll(captor.capture());

        List<?> savedAudit = captor.getValue();

        assertEquals(2, savedAudit.size());

        InventoryAdjustment first =
                (InventoryAdjustment) savedAudit.get(0);

        assertEquals(-2, first.getQuantityDelta());
        assertEquals(Long.valueOf(77L), first.getOrderId());
        assertEquals(8, first.getQuantityBefore());
        assertEquals(6, first.getQuantityAfter());
    }

    @Test
    void cancellationWritesRestorationAuditWithOrderId() {

        Product product = new Product(
                "KB-100", "Keyboard",
                new BigDecimal("10.00"), 2
        );

        CustomerOrder order = new CustomerOrder(
                "buyer@example.com",
                new BigDecimal("20.00")
        );

        // Simulate an order already persisted in the database.
        ReflectionTestUtils.setField(order, "id", 5L);

        order.addItem(new OrderItem(product, 2));

        when(orders.findByIdForUpdate(5L))
                .thenReturn(Optional.of(order));

        when(products.findBySkuForUpdate("KB-100"))
                .thenReturn(Optional.of(product));

        CustomerOrder result = service.cancel(5L);

        assertEquals(OrderStatus.CANCELLED, result.getStatus());

        // Initial stock 2 + cancelled quantity 2 = 4.
        assertEquals(4, product.getStock());

        ArgumentCaptor<List> captor =
                ArgumentCaptor.forClass(List.class);

        verify(adjustments).saveAll(captor.capture());

        List<?> savedAudit = captor.getValue();

        assertEquals(1, savedAudit.size());

        InventoryAdjustment audit =
                (InventoryAdjustment) savedAudit.get(0);

        assertEquals(2, audit.getQuantityDelta());
        assertEquals(2, audit.getQuantityBefore());
        assertEquals(4, audit.getQuantityAfter());
        assertEquals(Long.valueOf(5L), audit.getOrderId());
        assertEquals("ORDER_CANCELLED", audit.getReason());
    }

    @Test
    void retrievesExistingOrderSuccessfully() {

        CustomerOrder order = new CustomerOrder(
                "buyer@example.com",
                new BigDecimal("12.00")
        );

        ReflectionTestUtils.setField(order, "id", 12L);

        when(orders.findWithItemsById(12L))
                .thenReturn(Optional.of(order));

        CustomerOrder result = service.get(12L);

        assertNotNull(result);
        assertSame(order, result);
        assertEquals(12L, result.getId());
        assertEquals("buyer@example.com", result.getCustomerEmail());

        verify(orders).findWithItemsById(12L);
        verifyNoInteractions(products, adjustments);
    }

    @Test
    void throwsNotFoundWhenOrderDoesNotExist() {

        when(orders.findWithItemsById(404L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.get(404L)
        );

        verify(orders).findWithItemsById(404L);
        verifyNoInteractions(products, adjustments);
    }

    @Test
    void rejectsMoreThanTwentyDistinctNormalizedSkus() {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("buyer@example.com");
        List<CreateOrderRequest.OrderLineRequest> lines = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            CreateOrderRequest.OrderLineRequest line = new CreateOrderRequest.OrderLineRequest();
            line.setSku("SKU-" + i);
            line.setQuantity(1);
            lines.add(line);
        }
        request.setItems(lines);
        assertThrows(com.example.store.exception.InvalidInventoryAdjustmentException.class,
                () -> service.place(request));
        verifyNoInteractions(products, orders, adjustments);
    }

    @Test
    void duplicateNormalizedSkusCountAsOneDistinctSkuForPolicyLimit() {

        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerEmail("test@example.com");

        List<CreateOrderRequest.OrderLineRequest> lines = new ArrayList<>();

        for (int i = 0; i < 20; i++) {
            CreateOrderRequest.OrderLineRequest line =
                    new CreateOrderRequest.OrderLineRequest();

            line.setSku("SKU-" + i);
            line.setQuantity(1);
            lines.add(line);
        }

        CreateOrderRequest.OrderLineRequest duplicate =
                new CreateOrderRequest.OrderLineRequest();

        duplicate.setSku(" sku-0 ");
        duplicate.setQuantity(1);
        lines.add(duplicate);

        request.setItems(lines);

        for (int i = 0; i < 20; i++) {
            Product product = new Product(
                    "SKU-" + i,
                    "Item " + i,
                    BigDecimal.ONE,
                    5
            );

            when(products.findBySkuForUpdate("SKU-" + i))
                    .thenReturn(Optional.of(product));
        }

        when(orders.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CustomerOrder saved = service.place(request);

        assertEquals(20, saved.getItems().size());

        assertEquals(
                2,
                saved.getItems().stream()
                        .filter(item -> "SKU-0".equals(item.getSku()))
                        .findFirst()
                        .orElseThrow(AssertionError::new)
                        .getQuantity()
        );
    }
}
