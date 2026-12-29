package com.college.productmanagement.dto.cart;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CartResponse(
        Long cartId,
        Long userId,
        List<CartItemResponse> items,
        int totalItems,
        BigDecimal totalAmount,
        LocalDateTime updatedAt
) {
}
