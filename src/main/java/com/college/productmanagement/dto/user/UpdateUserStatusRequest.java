package com.college.productmanagement.dto.user;

import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "Enabled flag is required")
        Boolean enabled
) {
}
