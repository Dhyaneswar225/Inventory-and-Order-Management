package com.example.store.exception;

import com.example.store.exception.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsMissingResourcesTo404() {
        ResponseEntity<ApiError> response = handler.notFound(new ResourceNotFoundException("missing"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(404, response.getBody().getStatus());
    }

    @Test
    void mapsOrderLifecycleConflictsTo409() {
        ResponseEntity<ApiError> response = handler.orderConflict(new OrderConflictException("already cancelled"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().getStatus());
    }

    @Test
    void mapsInvalidInventoryAdjustmentsTo400() {
        ResponseEntity<ApiError> response = handler.invalidAdjustment(
                new InvalidInventoryAdjustmentException("invalid delta"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().getStatus());
    }

    @Test
    void mapsInvalidPaginationAndParameterTypesTo400() {
        ResponseEntity<ApiError> response = handler.badRequest(new IllegalArgumentException("page must be >= 0"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().getStatus());
        assertFalse(response.getBody().getMessages().isEmpty());
    }

    @Test
    void unexpectedErrorsUseGeneric500Message() {
        ResponseEntity<ApiError> response = handler.unexpected(new RuntimeException("secret database details"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("An unexpected error occurred.", response.getBody().getMessages().get(0));
        assertFalse(response.getBody().getMessages().get(0).contains("secret"));
    }

    @Test
    void mapsInsufficientStockTo409() {
        ResponseEntity<ApiError> response =
                handler.insufficientStock(
                        new InsufficientStockException("not enough stock")
                );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "not enough stock",
                response.getBody().getMessages().get(0)
        );
    }

    @Test
    void mapsDatabaseIntegrityViolationTo409() {
        ResponseEntity<ApiError> response =
                handler.integrity(
                        new org.springframework.dao.DataIntegrityViolationException(
                                "constraint"
                        )
                );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertTrue(
                response.getBody().getMessages().get(0)
                        .contains("SKU uniqueness")
        );
    }
}
