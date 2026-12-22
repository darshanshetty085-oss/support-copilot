package com.supportcopilot.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.supportcopilot.common.AppMetrics;
import com.supportcopilot.config.RagProperties;
import com.supportcopilot.document.DocumentChunker;
import com.supportcopilot.memory.ChatMessage;
import com.supportcopilot.memory.ConversationMemory;
import com.supportcopilot.memory.MemoryProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    private static final String DOCUMENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String TENANT_ID = "acme";
    private static final String USER_ID = "user-1";

    @Mock
    private VectorStore vectorStore;

    @Mock
    private AnswerGenerator answerGenerator;

    @Mock
    private ConversationMemory conversationMemory;

    private SimpleMeterRegistry meterRegistry;
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        chatService = new ChatService(
                vectorStore,
                answerGenerator,
                conversationMemory,
                new RagProperties(),
                new MemoryProperties(),
                new AppMetrics(meterRegistry));
    }

    @Test
    void answersWithRetrievedContextAndReturnsSources() {
        Document chunk = new Document(
                "Customers can return items within 30 days of delivery.",
                Map.of(
                        DocumentChunker.METADATA_TENANT_ID, TENANT_ID,
                        DocumentChunker.METADATA_DOCUMENT_ID, DOCUMENT_ID,
                        DocumentChunker.METADATA_FILE_NAME, "returns-policy.md",
                        DocumentChunker.METADATA_CHUNK_INDEX, 0,
                        DocumentChunker.METADATA_TOTAL_CHUNKS, 1));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(chunk));
        when(answerGenerator.generate(anyString(), anyString()))
                .thenReturn("You can return items within 30 days [1].");

        ChatResponse response = chatService.ask(
                new ChatRequest("What is the return window?", null, null), TENANT_ID, USER_ID);

        assertThat(response.answer()).isEqualTo("You can return items within 30 days [1].");
        assertThat(response.sources()).hasSize(1);
        assertThat(response.conversationId()).isNotBlank();
        ChatResponse.Source source = response.sources().get(0);
        assertThat(source.reference()).isEqualTo(1);
        assertThat(source.documentId()).isEqualTo(DOCUMENT_ID);
        assertThat(source.fileName()).isEqualTo("returns-policy.md");
        assertThat(source.chunkIndex()).isZero();
        assertThat(source.snippet()).contains("return items within 30 days");

        ArgumentCaptor<SearchRequest> searchCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(searchCaptor.capture());
        SearchRequest searchRequest = searchCaptor.getValue();
        assertThat(searchRequest.getQuery()).isEqualTo("What is the return window?");
        assertThat(searchRequest.getTopK()).isEqualTo(5);
        assertThat(searchRequest.getSimilarityThreshold()).isEqualTo(0.5);
        assertThat(searchRequest.hasFilterExpression()).isTrue();
        assertThat(searchRequest.getFilterExpression().toString())
                .contains("tenantId")
                .contains("acme")
                .doesNotContain("documentId");

        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(answerGenerator).generate(systemCaptor.capture(), userCaptor.capture());
        assertThat(systemCaptor.getValue()).contains("only the supplied context");
        assertThat(userCaptor.getValue())
                .contains("What is the return window?")
                .contains("return items within 30 days")
                .contains("returns-policy.md");

        verify(conversationMemory).recentMessages(response.conversationId(), TENANT_ID, USER_ID, 10);
        verify(conversationMemory).saveExchange(
                response.conversationId(),
                TENANT_ID,
                USER_ID,
                "What is the return window?",
                "You can return items within 30 days [1].");
        assertThat(meterRegistry.get(AppMetrics.CHAT_REQUESTS).tag("outcome", "answered").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void returnsFriendlyAnswerWhenNothingIsRetrieved() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        ChatResponse response = chatService.ask(new ChatRequest("Do you ship to Mars?", null, null), TENANT_ID, USER_ID);

        assertThat(response.answer()).isEqualTo(ChatService.NO_ANSWER);
        assertThat(response.sources()).isEmpty();
        assertThat(response.conversationId()).isNotBlank();
        verifyNoInteractions(answerGenerator);
        assertThat(meterRegistry.get(AppMetrics.CHAT_REQUESTS).tag("outcome", "no_answer").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void addsEarlierMessagesToPromptForFollowUpQuestion() {
        String conversationId = UUID.randomUUID().toString();
        when(conversationMemory.recentMessages(conversationId, TENANT_ID, USER_ID, 10))
                .thenReturn(List.of(
                        new ChatMessage(ChatMessage.USER, "What is the return window?"),
                        new ChatMessage(ChatMessage.ASSISTANT, "You can return items within 30 days [1].")));
        Document chunk = new Document(
                "Customers can return items within 30 days of delivery.",
                Map.of(
                        DocumentChunker.METADATA_TENANT_ID, TENANT_ID,
                        DocumentChunker.METADATA_DOCUMENT_ID, DOCUMENT_ID,
                        DocumentChunker.METADATA_FILE_NAME, "returns-policy.md",
                        DocumentChunker.METADATA_CHUNK_INDEX, 0));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(chunk));
        when(answerGenerator.generate(anyString(), anyString())).thenReturn("Gift cards cannot be returned [1].");

        ChatResponse response = chatService.ask(
                new ChatRequest("What about gift cards?", null, conversationId), TENANT_ID, USER_ID);

        assertThat(response.conversationId()).isEqualTo(conversationId);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(answerGenerator).generate(anyString(), userCaptor.capture());
        assertThat(userCaptor.getValue())
                .contains("Earlier conversation:")
                .contains("Customer: What is the return window?")
                .contains("Assistant: You can return items within 30 days [1].")
                .contains("Question:\nWhat about gift cards?");
        verify(conversationMemory).saveExchange(
                conversationId, TENANT_ID, USER_ID, "What about gift cards?", "Gift cards cannot be returned [1].");
    }

    @Test
    void answerWithoutMemoryDoesNotReadOrWriteHistory() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        ChatResponse response = chatService.answer("Where is my refund?", null, TENANT_ID);

        assertThat(response.answer()).isEqualTo(ChatService.NO_ANSWER);
        verifyNoInteractions(conversationMemory);
    }

    @Test
    void limitsSearchToRequestedDocuments() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        chatService.ask(new ChatRequest("Where is my refund?", List.of(DOCUMENT_ID), null), TENANT_ID, USER_ID);

        ArgumentCaptor<SearchRequest> searchCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(searchCaptor.capture());
        assertThat(searchCaptor.getValue().hasFilterExpression()).isTrue();
        assertThat(searchCaptor.getValue().getFilterExpression().toString())
                .contains("tenantId")
                .contains("acme")
                .contains("documentId")
                .contains(DOCUMENT_ID);
    }

    @Test
    void rejectsInvalidDocumentIdBeforeSearching() {
        assertThatThrownBy(() -> chatService.ask(
                new ChatRequest("Where is my refund?", List.of("bad-id"), null), TENANT_ID, USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("valid UUIDs");
        verifyNoInteractions(vectorStore, answerGenerator, conversationMemory);
    }

    @Test
    void rejectsInvalidTenantBeforeSearching() {
        assertThatThrownBy(() -> chatService.ask(new ChatRequest("Hi", null, null), "bad'tenant", USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tenant");
        verifyNoInteractions(vectorStore, answerGenerator, conversationMemory);
    }

    @Test
    void rejectsInvalidConversationIdBeforeSearching() {
        assertThatThrownBy(() -> chatService.ask(new ChatRequest("Hi", null, "not-a-uuid"), TENANT_ID, USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conversationId");
        verifyNoInteractions(vectorStore, answerGenerator, conversationMemory);
    }
}
