package com.supportcopilot.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class JpaConversationMemoryTest {

    private static final String CONVERSATION_ID = "22222222-2222-2222-2222-222222222222";
    private static final String TENANT_ID = "acme";
    private static final String USER_ID = "user-1";

    @Mock
    private ChatMessageRepository repository;

    @InjectMocks
    private JpaConversationMemory memory;

    @Test
    void returnsNewestMessagesOldestFirst() {
        Instant now = Instant.now();
        when(repository.findByConversationIdAndTenantIdAndUserIdOrderByCreatedAtDescIdDesc(
                eq(CONVERSATION_ID), eq(TENANT_ID), eq(USER_ID), any(Pageable.class)))
                .thenReturn(List.of(
                        new ChatMessageEntity(CONVERSATION_ID, TENANT_ID, USER_ID, ChatMessage.ASSISTANT, "Second answer.", now),
                        new ChatMessageEntity(CONVERSATION_ID, TENANT_ID, USER_ID, ChatMessage.USER, "Second question?", now)));

        List<ChatMessage> messages = memory.recentMessages(CONVERSATION_ID, TENANT_ID, USER_ID, 2);

        assertThat(messages).containsExactly(
                new ChatMessage(ChatMessage.USER, "Second question?"),
                new ChatMessage(ChatMessage.ASSISTANT, "Second answer."));
        ArgumentCaptor<Pageable> pageCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByConversationIdAndTenantIdAndUserIdOrderByCreatedAtDescIdDesc(
                eq(CONVERSATION_ID), eq(TENANT_ID), eq(USER_ID), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getPageSize()).isEqualTo(2);
    }

    @Test
    void returnsEmptyListWhenLimitIsZero() {
        assertThat(memory.recentMessages(CONVERSATION_ID, TENANT_ID, USER_ID, 0)).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void savesQuestionAndAnswerAsTwoMessages() {
        String longAnswer = "a".repeat(10050);

        memory.saveExchange(CONVERSATION_ID, TENANT_ID, USER_ID, "  Where is my order?  ", longAnswer);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMessageEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        List<ChatMessageEntity> saved = captor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getRole()).isEqualTo(ChatMessage.USER);
        assertThat(saved.get(0).getContent()).isEqualTo("  Where is my order?  ");
        assertThat(saved.get(0).getConversationId()).isEqualTo(CONVERSATION_ID);
        assertThat(saved.get(0).getTenantId()).isEqualTo(TENANT_ID);
        assertThat(saved.get(0).getUserId()).isEqualTo(USER_ID);
        assertThat(saved.get(1).getRole()).isEqualTo(ChatMessage.ASSISTANT);
        assertThat(saved.get(1).getContent()).hasSize(10000);
    }

    @Test
    void conversationIdsNormalizesBlankToNewUuidAndKeepsValidUuid() {
        String generated = ConversationIds.normalize(null);
        assertThat(generated).matches("[0-9a-f-]{36}");
        assertThat(ConversationIds.normalize("  ")).matches("[0-9a-f-]{36}");
        assertThat(ConversationIds.normalize(" 22222222-2222-2222-2222-222222222222 ")).isEqualTo(CONVERSATION_ID);
        assertThat(ConversationIds.normalize("AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA"))
                .isEqualTo("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        assertThatThrownBy(() -> ConversationIds.normalize("not-a-uuid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conversationId");
    }
}
