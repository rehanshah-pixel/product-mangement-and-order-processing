package com.college.productmanagement.dto.auth;

import com.college.productmanagement.dto.user.UserResponse;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserResponse user
) {
}
