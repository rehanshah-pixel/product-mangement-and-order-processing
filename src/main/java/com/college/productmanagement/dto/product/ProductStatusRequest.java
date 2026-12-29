package com.college.productmanagement.dto.product;

import jakarta.validation.constraints.NotNull;

public record ProductStatusRequest(
        @NotNull(message = "Enabled status is required")
        Boolean enabled
) {
}
