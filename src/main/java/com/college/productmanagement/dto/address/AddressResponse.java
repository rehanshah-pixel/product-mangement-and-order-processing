package com.college.productmanagement.dto.address;

import java.time.LocalDateTime;

public record AddressResponse(
        Long id,
        Long userId,
        String recipientName,
        String phone,
        String streetLine1,
        String streetLine2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean defaultAddress,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
