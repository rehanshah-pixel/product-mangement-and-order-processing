package com.college.productmanagement.dto.product;

import jakarta.validation.constraints.NotNull;

public record ProductCategoryAssignRequest(
        @NotNull(message = "Category ID is required")
        Long categoryId
) {
}
