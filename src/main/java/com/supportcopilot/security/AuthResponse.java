package com.supportcopilot.security;

import java.time.Instant;

public record AuthResponse(
        String token,
        String tokenType,
        Instant expiresAt,
        String email,
        String displayName,
        String tenantId,
        UserRole role) {
}
