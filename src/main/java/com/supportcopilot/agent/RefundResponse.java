package com.supportcopilot.agent;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
        String id,
        String orderNumber,
        String requestedBy,
        String reason,
        BigDecimal amount,
        String currency,
        RefundStatus status,
        Instant createdAt,
        String decidedBy,
        Instant decidedAt,
        String decisionNote) {

    public static RefundResponse from(RefundRequestEntity entity) {
        return new RefundResponse(
                entity.getId(),
                entity.getOrderNumber(),
                entity.getRequestedBy(),
                entity.getReason(),
                entity.getAmount(),
                entity.getCurrency(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getDecidedBy(),
                entity.getDecidedAt(),
                entity.getDecisionNote());
    }
}
