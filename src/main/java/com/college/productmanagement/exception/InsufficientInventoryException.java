package com.college.productmanagement.exception;

import java.util.Collections;
import java.util.List;

public class InsufficientInventoryException extends RuntimeException {

    private final List<String> details;

    public InsufficientInventoryException(String message) {
        super(message);
        this.details = Collections.emptyList();
    }

    public InsufficientInventoryException(String message, List<String> details) {
        super(message);
        this.details = details == null ? Collections.emptyList() : details;
    }

    public List<String> getDetails() {
        return details;
    }
}
