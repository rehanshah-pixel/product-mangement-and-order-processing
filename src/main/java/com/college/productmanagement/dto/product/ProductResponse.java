package com.college.productmanagement.dto.product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String name,
        String sku,
        String description,
        BigDecimal price,
        boolean enabled,
        Long categoryId,
        String categoryName,
        Integer availableQuantity,
        boolean inStock,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
