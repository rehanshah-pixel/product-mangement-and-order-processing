package com.college.productmanagement.dto.user;

import com.college.productmanagement.entity.enums.RoleName;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        RoleName role,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
