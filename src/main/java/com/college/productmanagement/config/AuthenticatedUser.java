package com.college.productmanagement.config;

import com.college.productmanagement.entity.enums.RoleName;

public record AuthenticatedUser(Long userId, String email, RoleName role) {
    public static final String REQUEST_ATTRIBUTE = "AUTHENTICATED_USER";
}
