package com.college.productmanagement.dto.order;

import com.college.productmanagement.entity.enums.OrderStatus;
import com.college.productmanagement.entity.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        String userEmail,
        Long addressId,
        String shippingAddress,
        OrderStatus status,
        PaymentStatus paymentStatus,
        String paymentMethod,
        String paymentReference,
        BigDecimal totalAmount,
        List<OrderItemResponse> items,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
