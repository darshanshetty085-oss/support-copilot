package com.supportcopilot.agent;

/**
 * Status of a refund request. New requests are PENDING until a human agent decides.
 */
public enum RefundStatus {
    PENDING,
    APPROVED,
    REJECTED
}
