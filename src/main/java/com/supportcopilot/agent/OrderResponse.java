package com.supportcopilot.agent;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        String id,
        String orderNumber,
        String customerEmail,
        String itemName,
        OrderStatus status,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt) {

    public static OrderResponse from(OrderEntity entity) {
        return new OrderResponse(
                entity.getId(),
                entity.getOrderNumber(),
                entity.getCustomerEmail(),
                entity.getItemName(),
                entity.getStatus(),
                entity.getTotalAmount(),
                entity.getCurrency(),
                entity.getCreatedAt());
    }
}
