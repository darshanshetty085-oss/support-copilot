package com.supportcopilot.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.supportcopilot.chat.ChatResponse;
import com.supportcopilot.chat.ChatService;
import com.supportcopilot.common.AppMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupportToolsTest {

    private static final String TENANT_ID = "acme";
    private static final String USER_ID = "user-1";
    private static final String USER_EMAIL = "darshan@example.com";

    @Mock
    private OrderService orderService;

    @Mock
    private RefundService refundService;

    @Mock
    private TicketService ticketService;

    @Mock
    private ChatService chatService;

    private SimpleMeterRegistry meterRegistry;
    private OrderEntity order;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        order = new OrderEntity(
                "33333333-3333-3333-3333-333333333333",
                TENANT_ID,
                "ORD-1001",
                USER_EMAIL,
                "Wireless Headphones",
                OrderStatus.DELIVERED,
                new BigDecimal("129.99"),
                "USD",
                Instant.now());
    }

    private SupportTools tools(boolean staff) {
        return new SupportTools(
                orderService, refundService, ticketService, chatService,
                new AppMetrics(meterRegistry), TENANT_ID, USER_ID, USER_EMAIL, staff);
    }

    @Test
    void getOrderStatusShowsVisibleOrderAndCountsToolCall() {
        when(orderService.findVisible("ORD-1001", TENANT_ID, USER_EMAIL, false))
                .thenReturn(Optional.of(order));

        String result = tools(false).getOrderStatus(" ORD-1001 ");

        assertThat(result)
                .contains("ORD-1001")
                .contains("DELIVERED")
                .contains("Wireless Headphones")
                .contains("129.99 USD")
                .contains(USER_EMAIL);
        assertThat(meterRegistry.get(AppMetrics.AGENT_TOOL_CALLS).tag("tool", "getOrderStatus").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void getOrderStatusHidesMissingOrForeignOrder() {
        when(orderService.findVisible("ORD-9999", TENANT_ID, USER_EMAIL, false)).thenReturn(Optional.empty());

        String result = tools(false).getOrderStatus("ORD-9999");

        assertThat(result).contains("ORD-9999").contains("not found");
    }

    @Test
    void staffToolsCanSeeAnyOrderOfTheTenant() {
        when(orderService.findVisible("ORD-1001", TENANT_ID, USER_EMAIL, true))
                .thenReturn(Optional.of(order));

        String result = tools(true).getOrderStatus("ORD-1001");

        assertThat(result).contains("DELIVERED");
    }

    @Test
    void requestRefundCreatesPendingRequestAndNeverMovesMoney() {
        when(orderService.findVisible("ORD-1001", TENANT_ID, USER_EMAIL, false))
                .thenReturn(Optional.of(order));
        when(refundService.findPending(TENANT_ID, "ORD-1001")).thenReturn(Optional.empty());
        RefundResponse created = new RefundResponse(
                "44444444-4444-4444-4444-444444444444",
                "ORD-1001",
                USER_EMAIL,
                "Broken on arrival",
                new BigDecimal("129.99"),
                "USD",
                RefundStatus.PENDING,
                Instant.now(),
                null,
                null,
                null);
        when(refundService.create(eq(order), eq(USER_EMAIL), eq("Broken on arrival"))).thenReturn(created);

        String result = tools(false).requestRefund("ORD-1001", "Broken on arrival");

        assertThat(result)
                .contains("44444444-4444-4444-4444-444444444444")
                .contains("PENDING")
                .contains("No money has been returned")
                .contains("human support agent");
        verify(refundService).create(order, USER_EMAIL, "Broken on arrival");
    }

    @Test
    void requestRefundReturnsExistingPendingRequestInsteadOfDuplicate() {
        when(orderService.findVisible("ORD-1001", TENANT_ID, USER_EMAIL, false))
                .thenReturn(Optional.of(order));
        RefundResponse existing = new RefundResponse(
                "44444444-4444-4444-4444-444444444444",
                "ORD-1001",
                USER_EMAIL,
                "Broken on arrival",
                new BigDecimal("129.99"),
                "USD",
                RefundStatus.PENDING,
                Instant.now(),
                null,
                null,
                null);
        when(refundService.findPending(TENANT_ID, "ORD-1001")).thenReturn(Optional.of(existing));

        String result = tools(false).requestRefund("ORD-1001", "Broken on arrival");

        assertThat(result).contains("already exists").contains("PENDING");
        verify(refundService, never()).create(any(), anyString(), any());
    }

    @Test
    void requestRefundOnMissingOrderCreatesNothing() {
        when(orderService.findVisible("ORD-9999", TENANT_ID, USER_EMAIL, false)).thenReturn(Optional.empty());

        String result = tools(false).requestRefund("ORD-9999", "Reason");

        assertThat(result).contains("not found").contains("No refund request was created");
        verify(refundService, never()).create(any(), anyString(), any());
    }

    @Test
    void createTicketUsesDefaultPriorityWhenMissing() {
        when(ticketService.create("Cannot log in", "Password reset fails", TicketPriority.MEDIUM, TENANT_ID, USER_ID, USER_EMAIL))
                .thenReturn(new TicketResponse(
                        "55555555-5555-5555-5555-555555555555",
                        "Cannot log in",
                        "Password reset fails",
                        TicketPriority.MEDIUM,
                        TicketStatus.OPEN,
                        Instant.now()));

        String result = tools(false).createTicket("Cannot log in", "Password reset fails", null);

        assertThat(result).contains("55555555-5555-5555-5555-555555555555").contains("MEDIUM").contains("OPEN");
    }

    @Test
    void createTicketRejectsUnknownPriority() {
        String result = tools(false).createTicket("Cannot log in", "Details", "URGENT");

        assertThat(result).contains("LOW, MEDIUM or HIGH");
        verifyNoInteractions(ticketService);
    }

    @Test
    void searchKnowledgeBaseDelegatesToChatServiceWithoutMemory() {
        when(chatService.answer("What is the return window?", null, TENANT_ID))
                .thenReturn(new ChatResponse("You have 30 days [1].", List.of(), null));

        String result = tools(false).searchKnowledgeBase("  What is the return window?  ");

        assertThat(result).isEqualTo("You have 30 days [1].");
        verify(chatService).answer("What is the return window?", null, TENANT_ID);
    }
}
