package com.supportcopilot.memory;

import java.util.List;

/**
 * Stores the messages of a conversation. A conversation belongs to one user in one tenant,
 * so another user can never read it.
 */
public interface ConversationMemory {

    /**
     * Returns up to {@code limit} most recent messages of the conversation, oldest first.
     */
    List<ChatMessage> recentMessages(String conversationId, String tenantId, String userId, int limit);

    /**
     * Saves one question and its answer as two messages.
     */
    void saveExchange(String conversationId, String tenantId, String userId, String question, String answer);
}
