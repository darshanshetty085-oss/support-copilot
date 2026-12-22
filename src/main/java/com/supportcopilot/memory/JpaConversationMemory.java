package com.supportcopilot.memory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * PostgreSQL implementation of conversation memory. Every read and write is limited to one
 * conversation of one user in one tenant.
 */
@Service
public class JpaConversationMemory implements ConversationMemory {

    private static final int MAX_CONTENT_LENGTH = 10000;

    private final ChatMessageRepository repository;

    public JpaConversationMemory(ChatMessageRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<ChatMessage> recentMessages(String conversationId, String tenantId, String userId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        List<ChatMessageEntity> newestFirst = repository
                .findByConversationIdAndTenantIdAndUserIdOrderByCreatedAtDescIdDesc(
                        conversationId, tenantId, userId, PageRequest.of(0, limit));
        List<ChatMessage> messages = new ArrayList<>(newestFirst.size());
        for (int index = newestFirst.size() - 1; index >= 0; index--) {
            ChatMessageEntity entity = newestFirst.get(index);
            messages.add(new ChatMessage(entity.getRole(), entity.getContent()));
        }
        return messages;
    }

    @Override
    public void saveExchange(String conversationId, String tenantId, String userId, String question, String answer) {
        Instant now = Instant.now();
        repository.saveAll(List.of(
                new ChatMessageEntity(
                        conversationId, tenantId, userId, ChatMessage.USER, truncate(question), now),
                new ChatMessageEntity(
                        conversationId, tenantId, userId, ChatMessage.ASSISTANT, truncate(answer), now)));
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= MAX_CONTENT_LENGTH ? text : text.substring(0, MAX_CONTENT_LENGTH);
    }
}
