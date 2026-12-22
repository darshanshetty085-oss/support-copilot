package com.supportcopilot.agent;

public class RefundNotFoundException extends RuntimeException {

    public RefundNotFoundException(String id) {
        super("Refund request not found: " + id);
    }
}
