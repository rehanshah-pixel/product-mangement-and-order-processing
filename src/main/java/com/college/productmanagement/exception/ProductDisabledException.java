package com.college.productmanagement.exception;

public class ProductDisabledException extends RuntimeException {
    public ProductDisabledException(String message) {
        super(message);
    }
}
