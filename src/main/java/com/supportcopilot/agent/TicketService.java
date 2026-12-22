package com.supportcopilot.agent;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Creates support tickets in the tenant of the user.
 */
@Service
public class TicketService {

    private static final int MAX_SUBJECT_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 4000;

    private final TicketRepository repository;

    public TicketService(TicketRepository repository) {
        this.repository = repository;
    }

    public TicketResponse create(
            String subject,
            String description,
            TicketPriority priority,
            String tenantId,
            String userId,
            String userEmail) {
        TicketEntity entity = new TicketEntity(
                UUID.randomUUID().toString(),
                tenantId,
                userId,
                userEmail,
                truncate(subject.trim(), MAX_SUBJECT_LENGTH),
                truncate(description == null ? "" : description.trim(), MAX_DESCRIPTION_LENGTH),
                priority == null ? TicketPriority.MEDIUM : priority,
                Instant.now());
        repository.save(entity);
        return TicketResponse.from(entity);
    }

    private static String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}
