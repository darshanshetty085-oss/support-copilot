package com.supportcopilot.memory;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Conversation ids are UUIDs. When a request does not send one, a new conversation starts.
 */
public final class ConversationIds {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private ConversationIds() {
    }

    public static String normalize(String rawConversationId) {
        if (rawConversationId == null || rawConversationId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        String conversationId = rawConversationId.trim().toLowerCase(Locale.ROOT);
        if (!UUID_PATTERN.matcher(conversationId).matches()) {
            throw new IllegalArgumentException("conversationId must be a valid UUID.");
        }
        return conversationId;
    }
}
