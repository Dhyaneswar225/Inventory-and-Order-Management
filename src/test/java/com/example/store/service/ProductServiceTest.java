
package com.example.store.service;

import com.example.store.dto.CreateProductRequest;
import com.example.store.entity.Product;
import com.example.store.repository.ProductRepository;
import com.example.store.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository repository;

    @InjectMocks
    private ProductService service;

    private Product product;

    @BeforeEach
    void setUp() {
        product = new Product("KB-100", "Mechanical Keyboard",
                new BigDecimal("2499.00"), 20); // Creates a real product
    }

    @Test
    void createProductSuccessfully() {
        CreateProductRequest request = new CreateProductRequest();
        request.setSku("KB-100");
        request.setName("Mechanical Keyboard");
        request.setPrice(new BigDecimal("2499.00"));
        request.setStock(20);

        when(repository.existsBySku("KB-100")).thenReturn(false);
        when(repository.save(any(Product.class))).thenReturn(product);

        Product result = service.create(request);

        assertNotNull(result);
        assertEquals("KB-100", result.getSku());
        assertEquals("Mechanical Keyboard", result.getName());
        assertEquals(new BigDecimal("2499.00"), result.getPrice());
        verify(repository).save(any(Product.class));
    }

    @Test
    void getProductSuccessfully() {
        when(repository.findById(1L)).thenReturn(Optional.of(product));

        Product result = service.get(1L); // Retrieves the product

        assertNotNull(result);
        assertEquals("KB-100", result.getSku());
        assertEquals("Mechanical Keyboard", result.getName());
    }

    @Test
    void listProductsSuccessfully() {
        Pageable pageable = PageRequest.of(0, 20); // Requests the first page
        Page<Product> page = new PageImpl<>(
                Collections.singletonList(product), pageable, 1);

        when(repository.findAll(any(Pageable.class))).thenReturn(page); // Simulates paginated results

        Page<Product> result = service.list(0, 20); // Retrieves the product page

        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());
        assertEquals("KB-100", result.getContent().get(0).getSku());
    }

    @Test
    void createProductWithDuplicateSkuThrowsException() {
        CreateProductRequest request = new CreateProductRequest(); // Prepares a duplicate SKU request
        request.setSku("KB-100");
        request.setName("Mechanical Keyboard");
        request.setPrice(new BigDecimal("2499.00"));
        request.setStock(20);

        when(repository.existsBySku("KB-100")).thenReturn(true); 

        assertThrows(DataIntegrityViolationException.class,
                () -> service.create(request)); // Verifies duplicate SKU rejection

        verify(repository, never()).save(any(Product.class)); // Ensures duplicate product is not saved
    }

    @Test
    void normalizesSkuToUppercaseAndTrimsName() {
        CreateProductRequest request = new CreateProductRequest();
        request.setSku("  kb-200 "); request.setName("  Compact Keyboard  ");
        request.setPrice(new BigDecimal("12.00")); request.setStock(0);
        when(repository.existsBySku("KB-200")).thenReturn(false);
        when(repository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Product result = service.create(request);
        assertEquals("KB-200", result.getSku());
        assertEquals("Compact Keyboard", result.getName());
    }

    @Test
    void rejectsInvalidPagination() {
        assertThrows(com.example.store.exception.InvalidInventoryAdjustmentException.class, () -> service.list(-1, 20));
        assertThrows(com.example.store.exception.InvalidInventoryAdjustmentException.class, () -> service.list(0, 101));
        verify(repository, never()).findAll(any(Pageable.class));
    }

    @Test
    void missingProductReturnsNotFound() {
        when(repository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(com.example.store.exception.ResourceNotFoundException.class, () -> service.get(404L));
    }

    @Test
    void acceptsMaximumPageSizeAndRequestsStableIdSort() {
        when(repository.findAll(any(Pageable.class))).thenReturn(Page.empty(PageRequest.of(0, 100)));
        service.list(0, 100);
        org.mockito.ArgumentCaptor<Pageable> captor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(captor.capture());
        assertEquals(100, captor.getValue().getPageSize());
        assertEquals("id", captor.getValue().getSort().iterator().next().getProperty());
    }

}
