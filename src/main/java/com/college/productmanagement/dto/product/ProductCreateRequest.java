package com.college.productmanagement.dto.product;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProductCreateRequest(
        @NotBlank(message = "Product name is required")
        @Size(min = 2, max = 150, message = "Product name must be between 2 and 150 characters")
        String name,

        @NotBlank(message = "SKU is required")
        @Size(min = 2, max = 60, message = "SKU must be between 2 and 60 characters")
        String sku,

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Price must have at most 10 integer digits and 2 decimals")
        BigDecimal price,

        @NotNull(message = "Initial inventory quantity is required")
        @Min(value = 0, message = "Initial inventory quantity cannot be negative")
        Integer initialStock,

        Long categoryId,

        Boolean enabled
) {
}
