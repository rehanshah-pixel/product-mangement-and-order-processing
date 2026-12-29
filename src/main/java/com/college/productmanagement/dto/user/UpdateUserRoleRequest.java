package com.college.productmanagement.dto.user;

import com.college.productmanagement.entity.enums.RoleName;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(
        @NotNull(message = "Role is required (USER, ADMIN, or SUPER_ADMIN)")
        RoleName role
) {
}
