package com.supportcopilot.memory;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {

    List<ChatMessageEntity> findByConversationIdAndTenantIdAndUserIdOrderByCreatedAtDescIdDesc(
            String conversationId, String tenantId, String userId, Pageable pageable);
}
