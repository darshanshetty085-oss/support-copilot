package com.supportcopilot.agent;

import jakarta.validation.constraints.Size;

/**
 * Optional note from the human agent who approves or rejects a refund request.
 */
public record RefundDecisionRequest(
        @Size(max = 1000, message = "note must be at most 1000 characters")
        String note) {
}
