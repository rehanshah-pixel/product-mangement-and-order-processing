package com.college.productmanagement.dto.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartValidationResponse(
        boolean valid,
        BigDecimal totalAmount,
        int totalItems,
        List<String> issues
) {
}
