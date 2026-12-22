package com.supportcopilot.security;

/**
 * Roles in the system. CUSTOMER can ask questions. AGENT and ADMIN can upload and delete
 * documents. ADMIN can do everything an AGENT can do.
 */
public enum UserRole {
    CUSTOMER,
    AGENT,
    ADMIN
}
