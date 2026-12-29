package com.college.productmanagement.exception;

import java.util.Collections;
import java.util.List;

public class CartValidationException extends RuntimeException {

    private final List<String> issues;

    public CartValidationException(String message, List<String> issues) {
        super(message);
        this.issues = issues == null ? Collections.emptyList() : issues;
    }

    public List<String> getIssues() {
        return issues;
    }
}
