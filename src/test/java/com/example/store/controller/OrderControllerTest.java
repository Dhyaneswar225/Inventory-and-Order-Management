
package com.example.store.controller;

import com.example.store.dto.CreateOrderRequest;
import com.example.store.dto.OrderResponse;
import com.example.store.entity.CustomerOrder;
import com.example.store.service.OrderService;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.test.util.ReflectionTestUtils;

class OrderControllerTest {

    @Test
    void placeDelegatesAndReturnsCreatedOrder() {

        OrderService service = mock(OrderService.class);

        CustomerOrder order = new CustomerOrder(
                "a@example.com",
                new BigDecimal("4.00")
        );

        CreateOrderRequest request = new CreateOrderRequest();

        when(service.place(request)).thenReturn(order);

        OrderController controller = new OrderController(service);

        var response = controller.place(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(
                "a@example.com",
                response.getBody().getCustomerEmail()
        );

        assertEquals(
                new BigDecimal("4.00"),
                response.getBody().getTotal()
        );

        verify(service, times(1)).place(request);
        verifyNoMoreInteractions(service);
    }

    @Test
    void getDelegatesIdAndReturnsOrderResponse() {

        OrderService service = mock(OrderService.class);

        CustomerOrder order = new CustomerOrder(
                "a@example.com",
                new BigDecimal("25.00")
        );

        ReflectionTestUtils.setField(order, "id", 3L);

        when(service.get(3L)).thenReturn(order);

        OrderController controller = new OrderController(service);

        OrderResponse response = controller.get(3L);

        assertNotNull(response);

        // Verify response fields
        assertEquals(3L, response.getId());
        assertEquals("a@example.com", response.getCustomerEmail());
        assertEquals(new BigDecimal("25.00"), response.getTotal());
        assertEquals("PLACED", response.getStatus());
        assertNotNull(response.getCreatedAt());
        assertNotNull(response.getItems());

        // Verify service delegation
        verify(service, times(1)).get(3L);
        verifyNoMoreInteractions(service);
    }

    @Test
    void cancelDelegatesIdAndReturnsUpdatedOrderResponse() {

        OrderService service = mock(OrderService.class);

        CustomerOrder cancelledOrder = new CustomerOrder(
                "a@example.com",
                new BigDecimal("25.00")
        );

        ReflectionTestUtils.setField(cancelledOrder, "id", 3L);

        cancelledOrder.cancel();

        when(service.cancel(3L)).thenReturn(cancelledOrder);

        OrderController controller = new OrderController(service);

        OrderResponse response = controller.cancel(3L);

        assertNotNull(response);

        // Verify response fields
        assertEquals(3L, response.getId());
        assertEquals("a@example.com", response.getCustomerEmail());
        assertEquals(new BigDecimal("25.00"), response.getTotal());
        assertEquals("CANCELLED", response.getStatus());
        assertNotNull(response.getCreatedAt());
        assertNotNull(response.getItems());

        // Verify service delegation
        verify(service, times(1)).cancel(3L);
        verifyNoMoreInteractions(service);
    }
}
