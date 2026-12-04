package com.example.store.exception;
public class OrderConflictException extends RuntimeException {
    public OrderConflictException(String message) { super(message); }
}
