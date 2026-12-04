package com.example.store.controller;

import com.example.store.dto.CreateProductRequest;
import com.example.store.entity.Product;
import com.example.store.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import java.math.BigDecimal;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductControllerTest {
    @Test void createDelegatesAndReturns201Dto() {
        ProductService service = mock(ProductService.class);
        Product product = new Product("SKU-1", "Widget", new BigDecimal("2.50"), 4);
        when(service.create(any())).thenReturn(product);
        CreateProductRequest request = new CreateProductRequest();
        ProductController controller = new ProductController(service);
        var response = controller.create(request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("SKU-1", response.getBody().getSku());
        verify(service).create(request);
    }
    @Test void getDelegatesId() {
        ProductService service = mock(ProductService.class);
        when(service.get(7L)).thenReturn(new Product("A", "Alpha", BigDecimal.ONE, 0));
        ProductController controller = new ProductController(service);
        assertEquals("A", controller.get(7L).getSku());
        verify(service).get(7L);
    }
    @Test void listDelegatesPaginationAndBuildsPageDto() {
        ProductService service = mock(ProductService.class);
        Product product = new Product("A", "Alpha", BigDecimal.ONE, 0);
        when(service.list(1, 5)).thenReturn(new PageImpl<>(Collections.singletonList(product), PageRequest.of(1,5), 6));
        var result = new ProductController(service).list(1,5);
        assertEquals(1, result.getPage()); assertEquals(5, result.getSize());
        assertEquals(6, result.getTotalElements()); assertEquals("A", result.getItems().get(0).getSku());
        verify(service).list(1,5);
    }
}
