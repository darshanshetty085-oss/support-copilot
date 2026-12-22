package com.supportcopilot.agent;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Adds a sample order for a company. In a real system orders would come from the shop system.
 */
public record CreateOrderRequest(
        @NotBlank(message = "orderNumber must not be blank")
        @Size(max = 64, message = "orderNumber must be at most 64 characters")
        String orderNumber,

        @NotBlank(message = "customerEmail must not be blank")
        @Email(message = "customerEmail must be a valid email address")
        @Size(max = 254, message = "customerEmail must be at most 254 characters")
        String customerEmail,

        @NotBlank(message = "itemName must not be blank")
        @Size(max = 255, message = "itemName must be at most 255 characters")
        String itemName,

        @NotNull(message = "status must not be null")
        OrderStatus status,

        @NotNull(message = "totalAmount must not be null")
        @DecimalMin(value = "0.01", message = "totalAmount must be at least 0.01")
        @Digits(integer = 10, fraction = 2, message = "totalAmount must have at most 2 decimal places")
        BigDecimal totalAmount,

        @Size(min = 3, max = 3, message = "currency must be a 3-letter code")
        String currency) {
}
