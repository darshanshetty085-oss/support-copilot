package com.supportcopilot.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings. Set the secret with the JWT_SECRET environment variable in real use.
 */
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    /** HMAC secret for signing tokens. Must be at least 32 characters. */
    private String jwtSecret = "support-copilot-dev-secret-change-me-0123456789";

    /** Token lifetime in minutes. */
    private long jwtTtlMinutes = 60;

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public long getJwtTtlMinutes() {
        return jwtTtlMinutes;
    }

    public void setJwtTtlMinutes(long jwtTtlMinutes) {
        this.jwtTtlMinutes = jwtTtlMinutes;
    }
}
