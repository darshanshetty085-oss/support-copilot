package com.supportcopilot.memory;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Conversation memory settings.
 */
@ConfigurationProperties(prefix = "app.memory")
public class MemoryProperties {

    /** Number of earlier messages sent to the model with each new question. */
    private int maxMessages = 10;

    public int getMaxMessages() {
        return maxMessages;
    }

    public void setMaxMessages(int maxMessages) {
        this.maxMessages = maxMessages;
    }
}
