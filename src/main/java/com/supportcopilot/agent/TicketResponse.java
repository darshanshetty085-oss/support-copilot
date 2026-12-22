package com.supportcopilot.agent;

import java.time.Instant;

public record TicketResponse(
        String id,
        String subject,
        String description,
        TicketPriority priority,
        TicketStatus status,
        Instant createdAt) {

    public static TicketResponse from(TicketEntity entity) {
        return new TicketResponse(
                entity.getId(),
                entity.getSubject(),
                entity.getDescription(),
                entity.getPriority(),
                entity.getStatus(),
                entity.getCreatedAt());
    }
}
