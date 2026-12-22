package com.supportcopilot.security;

/**
 * Builds the Qdrant filter part that limits a search to one tenant.
 * The tenant id comes from a validated company slug, so it has no quotes or special characters.
 */
public final class TenantFilter {

    private TenantFilter() {
    }

    public static String expression(String tenantId) {
        if (tenantId == null || !tenantId.matches("[a-z0-9-]{1,64}")) {
            throw new IllegalArgumentException("Invalid tenant id.");
        }
        return "tenantId == '" + tenantId + "'";
    }
}
