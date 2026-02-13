package com.example.cache.exception;

/**
 * Custom exception thrown when a product is not found.
 * Spring's @ExceptionHandler will catch this and return a 404 response.
 */
public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(String message) {
        super(message);
    }
}
