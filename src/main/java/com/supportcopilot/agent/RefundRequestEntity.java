package com.supportcopilot.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A refund request. The agent can only create a PENDING request. A human agent (role AGENT or
 * ADMIN) must approve or reject it. No money moves in this project; the status shows the decision.
 */
@Entity
@Table(name = "refund_requests")
public class RefundRequestEntity {

    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "order_number", nullable = false, length = 64)
    private String orderNumber;

    @Column(name = "requested_by", nullable = false, length = 254)
    private String requestedBy;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RefundStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "decided_by", length = 254)
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_note", length = 1000)
    private String decisionNote;

    protected RefundRequestEntity() {
        // Required by JPA.
    }

    public RefundRequestEntity(
            String id,
            String tenantId,
            String orderNumber,
            String requestedBy,
            String reason,
            BigDecimal amount,
            String currency,
            Instant createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.orderNumber = orderNumber;
        this.requestedBy = requestedBy;
        this.reason = reason;
        this.amount = amount;
        this.currency = currency;
        this.createdAt = createdAt;
        this.status = RefundStatus.PENDING;
    }

    public void approve(String decidedBy, String note, Instant decidedAt) {
        this.status = RefundStatus.APPROVED;
        this.decidedBy = decidedBy;
        this.decisionNote = note;
        this.decidedAt = decidedAt;
    }

    public void reject(String decidedBy, String note, Instant decidedAt) {
        this.status = RefundStatus.REJECTED;
        this.decidedBy = decidedBy;
        this.decisionNote = note;
        this.decidedAt = decidedAt;
    }

    public String getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getDecisionNote() {
        return decisionNote;
    }
}
