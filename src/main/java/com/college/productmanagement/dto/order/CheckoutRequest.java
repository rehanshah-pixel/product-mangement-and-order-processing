package com.college.productmanagement.dto.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        @NotNull(message = "Shipping address ID is required")
        Long addressId,

        @NotBlank(message = "Payment method is required (e.g., CARD, UPI, NET_BANKING, COD)")
        @Size(max = 40, message = "Payment method must not exceed 40 characters")
        String paymentMethod,

        /**
         * Optional flag solely for demonstrating/testing that inventory is NOT
         * reduced when payment fails during checkout. Defaults to false.
         */
        Boolean simulatePaymentFailure
) {
}
