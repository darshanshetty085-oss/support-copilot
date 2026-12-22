package com.supportcopilot.agent;

import com.supportcopilot.common.AppMetrics;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Refund workflow: the agent creates a PENDING request, and a human agent approves or rejects
 * it. Every query is limited to the tenant of the caller.
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    private static final int MAX_TEXT_LENGTH = 1000;
    private static final String DEFAULT_REASON = "Customer requested a refund";

    private final RefundRepository repository;
    private final AppMetrics metrics;

    public RefundService(RefundRepository repository, AppMetrics metrics) {
        this.repository = repository;
        this.metrics = metrics;
    }

    public RefundResponse create(OrderEntity order, String requestedBy, String reason) {
        String cleanReason = reason == null || reason.isBlank() ? DEFAULT_REASON : truncate(reason.trim());
        RefundRequestEntity entity = new RefundRequestEntity(
                UUID.randomUUID().toString(),
                order.getTenantId(),
                order.getOrderNumber(),
                requestedBy,
                cleanReason,
                order.getTotalAmount(),
                order.getCurrency(),
                Instant.now());
        repository.save(entity);
        log.info("Refund request {} created for order {}", entity.getId(), entity.getOrderNumber());
        return RefundResponse.from(entity);
    }

    public Optional<RefundResponse> findPending(String tenantId, String orderNumber) {
        return repository
                .findFirstByTenantIdAndOrderNumberAndStatus(tenantId, orderNumber, RefundStatus.PENDING)
                .map(RefundResponse::from);
    }

    public List<RefundResponse> list(String tenantId) {
        return repository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(RefundResponse::from)
                .toList();
    }

    public RefundResponse decide(String id, String tenantId, String decidedBy, boolean approve, String note) {
        RefundRequestEntity entity = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RefundNotFoundException(id));
        if (entity.getStatus() != RefundStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Refund request " + id + " is already " + entity.getStatus() + ".");
        }
        String cleanNote = note == null || note.isBlank() ? null : truncate(note.trim());
        if (approve) {
            entity.approve(decidedBy, cleanNote, Instant.now());
        } else {
            entity.reject(decidedBy, cleanNote, Instant.now());
        }
        repository.save(entity);
        metrics.refundDecision(approve ? "approved" : "rejected");
        log.info("Refund request {} {} by {}", id, entity.getStatus(), decidedBy);
        return RefundResponse.from(entity);
    }

    private static String truncate(String text) {
        return text.length() <= MAX_TEXT_LENGTH ? text : text.substring(0, MAX_TEXT_LENGTH);
    }
}
