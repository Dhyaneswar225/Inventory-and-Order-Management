package com.example.store.controller;

import com.example.store.entity.CustomerOrder;
import com.example.store.entity.InventoryAdjustment;
import com.example.store.entity.Product;
import com.example.store.service.InventoryAdjustmentService;
import com.example.store.service.OrderService;
import com.example.store.service.ProductService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        ProductController.class,
        OrderController.class,
        InventoryAdjustmentController.class
})
class ControllerHttpStatusTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProductService productService;

    @MockBean
    private OrderService orderService;

    @MockBean
    private InventoryAdjustmentService inventoryAdjustmentService;


    // 1. Product retrieval: HTTP 200

    @Test
    void productGetReturnsHttp200AndProductResponse() throws Exception {

        Product product = new Product(
                "SKU-1",
                "Keyboard",
                new BigDecimal("25.00"),
                10
        );

        ReflectionTestUtils.setField(product, "id", 7L);

        when(productService.get(7L)).thenReturn(product);

        mockMvc.perform(get("/api/products/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.sku").value("SKU-1"))
                .andExpect(jsonPath("$.name").value("Keyboard"))
                .andExpect(jsonPath("$.price").value(25.00))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        verify(productService).get(7L);
        verifyNoMoreInteractions(productService);
    }


    // 2. Product listing: HTTP 200

    @Test
    void productListReturnsHttp200AndPaginatedResponse() throws Exception {

        Product product = new Product(
                "SKU-2",
                "Mouse",
                new BigDecimal("15.00"),
                20
        );

        when(productService.list(1, 5))
                .thenReturn(new PageImpl<>(
                        Collections.singletonList(product),
                        PageRequest.of(1, 5),
                        6
                ));

        mockMvc.perform(get("/api/products")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].sku").value("SKU-2"))
                .andExpect(jsonPath("$.items[0].name").value("Mouse"));

        verify(productService).list(1, 5);
        verifyNoMoreInteractions(productService);
    }


    // 3. Order retrieval: HTTP 200

    @Test
    void orderGetReturnsHttp200AndOrderResponse() throws Exception {

        CustomerOrder order = new CustomerOrder(
                "customer@example.com",
                new BigDecimal("25.00")
        );

        ReflectionTestUtils.setField(order, "id", 3L);

        when(orderService.get(3L)).thenReturn(order);

        mockMvc.perform(get("/api/orders/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerEmail")
                        .value("customer@example.com"))
                .andExpect(jsonPath("$.total").value(25.00))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(0));

        verify(orderService).get(3L);
        verifyNoMoreInteractions(orderService);
    }


    // 4. Order cancellation: HTTP 200

    @Test
    void orderCancelReturnsHttp200AndCancelledOrderResponse()
            throws Exception {

        CustomerOrder order = new CustomerOrder(
                "customer@example.com",
                new BigDecimal("25.00")
        );

        ReflectionTestUtils.setField(order, "id", 3L);

        order.cancel();

        when(orderService.cancel(3L)).thenReturn(order);

        mockMvc.perform(post("/api/orders/3/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerEmail")
                        .value("customer@example.com"))
                .andExpect(jsonPath("$.total").value(25.00))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(0));

        verify(orderService).cancel(3L);
        verifyNoMoreInteractions(orderService);
    }


    // 5. Inventory history: HTTP 200

    @Test
    void inventoryHistoryReturnsHttp200AndPaginatedResponse()
            throws Exception {

        Product product = new Product(
                "SKU-3",
                "Monitor",
                new BigDecimal("150.00"),
                10
        );

        InventoryAdjustment adjustment =
                new InventoryAdjustment(
                        product,
                        5,
                        5,
                        10,
                        "Stock correction",
                        null
                );

        when(inventoryAdjustmentService.historyBySku("SKU-3", 0, 20))
                .thenReturn(new PageImpl<>(
                        Collections.singletonList(adjustment),
                        PageRequest.of(0, 20),
                        1
                ));

        mockMvc.perform(get("/api/inventory/SKU-3/adjustments")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].sku").value("SKU-3"))
                .andExpect(jsonPath("$.items[0].quantityDelta").value(5))
                .andExpect(jsonPath("$.items[0].quantityBefore").value(5))
                .andExpect(jsonPath("$.items[0].quantityAfter").value(10));

        verify(inventoryAdjustmentService)
                .historyBySku("SKU-3", 0, 20);

        verifyNoMoreInteractions(inventoryAdjustmentService);
    }
}
