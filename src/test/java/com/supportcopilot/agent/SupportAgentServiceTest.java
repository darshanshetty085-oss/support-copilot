package com.supportcopilot.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.supportcopilot.chat.ChatService;
import com.supportcopilot.common.AppMetrics;
import com.supportcopilot.memory.ChatMessage;
import com.supportcopilot.memory.ConversationMemory;
import com.supportcopilot.memory.MemoryProperties;
import com.supportcopilot.security.UserRole;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupportAgentServiceTest {

    private static final String TENANT_ID = "acme";
    private static final String USER_ID = "user-1";
    private static final String USER_EMAIL = "darshan@example.com";

    @Mock
    private SupportAgent supportAgent;

    @Mock
    private OrderService orderService;

    @Mock
    private RefundService refundService;

    @Mock
    private TicketService ticketService;

    @Mock
    private ChatService chatService;

    @Mock
    private ConversationMemory conversationMemory;

    private SimpleMeterRegistry meterRegistry;
    private SupportAgentService service;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        service = new SupportAgentService(
                supportAgent,
                orderService,
                refundService,
                ticketService,
                chatService,
                conversationMemory,
                new MemoryProperties(),
                new AppMetrics(meterRegistry));
    }

    @Test
    void passesHistoryQuestionAndToolsToTheAgentAndSavesExchange() {
        String conversationId = UUID.randomUUID().toString();
        when(conversationMemory.recentMessages(conversationId, TENANT_ID, USER_ID, 10))
                .thenReturn(List.of(new ChatMessage(ChatMessage.USER, "Where is my order?")));
        when(supportAgent.chat(anyString(), anyString(), any(SupportTools.class)))
                .thenReturn("Order ORD-1001 is DELIVERED.");

        AgentResponse response = service.chat(
                new AgentRequest("  When will it arrive?  ", conversationId),
                TENANT_ID, USER_ID, USER_EMAIL, UserRole.CUSTOMER);

        assertThat(response.answer()).isEqualTo("Order ORD-1001 is DELIVERED.");
        assertThat(response.conversationId()).isEqualTo(conversationId);
        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<SupportTools> toolsCaptor = ArgumentCaptor.forClass(SupportTools.class);
        verify(supportAgent).chat(systemCaptor.capture(), userCaptor.capture(), toolsCaptor.capture());
        assertThat(systemCaptor.getValue())
                .contains("Never say that a refund was approved")
                .contains("PENDING");
        assertThat(userCaptor.getValue())
                .contains("Earlier conversation:")
                .contains("Customer: Where is my order?")
                .contains("Customer question:\nWhen will it arrive?");
        verify(conversationMemory).saveExchange(
                conversationId, TENANT_ID, USER_ID, "When will it arrive?", "Order ORD-1001 is DELIVERED.");
        assertThat(meterRegistry.get(AppMetrics.AGENT_REQUESTS).tag("outcome", "answered").counter().count())
                .isEqualTo(1.0);

        // The captured tools hold the caller's context and the role flag.
        when(orderService.findVisible("ORD-1001", TENANT_ID, USER_EMAIL, false)).thenReturn(Optional.empty());
        assertThat(toolsCaptor.getValue().getOrderStatus("ORD-1001")).contains("not found");
    }

    @Test
    void returnsFallbackWhenAgentGivesBlankAnswer() {
        String conversationId = UUID.randomUUID().toString();
        when(conversationMemory.recentMessages(conversationId, TENANT_ID, USER_ID, 10)).thenReturn(List.of());
        when(supportAgent.chat(anyString(), anyString(), any(SupportTools.class))).thenReturn("   ");

        AgentResponse response = service.chat(
                new AgentRequest("Hello", conversationId), TENANT_ID, USER_ID, USER_EMAIL, UserRole.CUSTOMER);

        assertThat(response.answer()).isEqualTo(SupportAgentService.EMPTY_ANSWER);
        verify(conversationMemory).saveExchange(
                conversationId, TENANT_ID, USER_ID, "Hello", SupportAgentService.EMPTY_ANSWER);
    }

    @Test
    void generatesNewConversationIdWhenMissing() {
        when(conversationMemory.recentMessages(anyString(), eq(TENANT_ID), eq(USER_ID), anyInt()))
                .thenReturn(List.of());
        when(supportAgent.chat(anyString(), anyString(), any(SupportTools.class))).thenReturn("Hello.");

        AgentResponse response = service.chat(
                new AgentRequest("Hello", null), TENANT_ID, USER_ID, USER_EMAIL, UserRole.ADMIN);

        assertThat(response.conversationId()).matches("[0-9a-f-]{36}");
        verify(conversationMemory).recentMessages(response.conversationId(), TENANT_ID, USER_ID, 10);
    }

    @Test
    void recordsErrorMetricWhenAgentFails() {
        String conversationId = UUID.randomUUID().toString();
        when(conversationMemory.recentMessages(conversationId, TENANT_ID, USER_ID, 10)).thenReturn(List.of());
        when(supportAgent.chat(anyString(), anyString(), any(SupportTools.class)))
                .thenThrow(new IllegalStateException("OpenAI is down"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.chat(
                new AgentRequest("Hello", conversationId), TENANT_ID, USER_ID, USER_EMAIL, UserRole.CUSTOMER))
                .isInstanceOf(IllegalStateException.class);

        assertThat(meterRegistry.get(AppMetrics.AGENT_REQUESTS).tag("outcome", "error").counter().count())
                .isEqualTo(1.0);
    }
}
