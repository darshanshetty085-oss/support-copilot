package com.supportcopilot.memory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One stored chat message. Messages of one conversation are read back in order to give the
 * model the earlier turns of the chat.
 */
@Entity
@Table(
        name = "chat_messages",
        indexes = @Index(
                name = "idx_chat_messages_conversation",
                columnList = "conversation_id, tenant_id, user_id, created_at"))
public class ChatMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false, length = 36)
    private String conversationId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, length = 20)
    private String role;

    @Column(nullable = false, length = 10000)
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatMessageEntity() {
        // Required by JPA.
    }

    public ChatMessageEntity(
            String conversationId,
            String tenantId,
            String userId,
            String role,
            String content,
            Instant createdAt) {
        this.conversationId = conversationId;
        this.tenantId = tenantId;
        this.userId = userId;
        this.role = role;
        this.content = content;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getUserId() {
        return userId;
    }

    public String getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
