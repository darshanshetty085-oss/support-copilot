package com.supportcopilot.agent;

import com.supportcopilot.chat.ChatResponse;
import com.supportcopilot.chat.ChatService;
import com.supportcopilot.common.AppMetrics;
import java.util.Locale;
import java.util.Optional;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Tools the LLM can call during an agent chat. One instance is created per request and holds the
 * caller's tenant and user, so a tool can never read another tenant's data.
 * The tools only create PENDING refund requests. A human agent must approve them.
 */
public class SupportTools {

    private final OrderService orderService;
    private final RefundService refundService;
    private final TicketService ticketService;
    private final ChatService chatService;
    private final AppMetrics metrics;
    private final String tenantId;
    private final String userId;
    private final String userEmail;
    private final boolean staff;

    public SupportTools(
            OrderService orderService,
            RefundService refundService,
            TicketService ticketService,
            ChatService chatService,
            AppMetrics metrics,
            String tenantId,
            String userId,
            String userEmail,
            boolean staff) {
        this.orderService = orderService;
        this.refundService = refundService;
        this.ticketService = ticketService;
        this.chatService = chatService;
        this.metrics = metrics;
        this.tenantId = tenantId;
        this.userId = userId;
        this.userEmail = userEmail;
        this.staff = staff;
    }

    @Tool(
            name = "getOrderStatus",
            description = "Get the status and details of a customer order. Use the order number, for example ORD-1001.")
    public String getOrderStatus(
            @ToolParam(description = "The order number, for example ORD-1001") String orderNumber) {
        metrics.toolCall("getOrderStatus");
        Optional<OrderEntity> order = orderService.findVisible(clean(orderNumber), tenantId, userEmail, staff);
        if (order.isEmpty()) {
            return "Order " + clean(orderNumber) + " was not found for this customer.";
        }
        return describe(order.get());
    }

    @Tool(
            name = "requestRefund",
            description = "Create a refund request for an order of the current customer. "
                    + "The request stays PENDING until a human support agent approves or rejects it. "
                    + "This tool does not move money.")
    public String requestRefund(
            @ToolParam(description = "The order number, for example ORD-1001") String orderNumber,
            @ToolParam(description = "Short reason for the refund", required = false) String reason) {
        metrics.toolCall("requestRefund");
        Optional<OrderEntity> found = orderService.findVisible(clean(orderNumber), tenantId, userEmail, staff);
        if (found.isEmpty()) {
            return "Order " + clean(orderNumber)
                    + " was not found for this customer. No refund request was created.";
        }
        OrderEntity order = found.get();
        Optional<RefundResponse> pending = refundService.findPending(tenantId, order.getOrderNumber());
        if (pending.isPresent()) {
            return "Refund request " + pending.get().id() + " for order " + order.getOrderNumber()
                    + " already exists with status PENDING. A human support agent must approve or reject it.";
        }
        RefundResponse refund = refundService.create(order, userEmail, reason);
        return "Refund request " + refund.id() + " created for order " + refund.orderNumber()
                + ", amount " + refund.amount().toPlainString() + " " + refund.currency()
                + ", status PENDING. No money has been returned. "
                + "A human support agent must approve or reject this request.";
    }

    @Tool(
            name = "createTicket",
            description = "Create a support ticket when the knowledge base has no answer or the "
                    + "customer asks for a human.")
    public String createTicket(
            @ToolParam(description = "Short subject of the ticket") String subject,
            @ToolParam(description = "What the customer needs help with", required = false) String description,
            @ToolParam(description = "Priority: LOW, MEDIUM or HIGH. Default is MEDIUM.", required = false)
            String priority) {
        metrics.toolCall("createTicket");
        if (subject == null || subject.isBlank()) {
            return "Please provide a short subject for the support ticket.";
        }
        TicketPriority parsedPriority;
        if (priority == null || priority.isBlank()) {
            parsedPriority = TicketPriority.MEDIUM;
        } else {
            try {
                parsedPriority = TicketPriority.valueOf(priority.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return "Priority must be LOW, MEDIUM or HIGH.";
            }
        }
        TicketResponse ticket = ticketService.create(
                subject, description, parsedPriority, tenantId, userId, userEmail);
        return "Support ticket " + ticket.id() + " created with priority " + ticket.priority()
                + " and status " + ticket.status() + ".";
    }

    @Tool(
            name = "searchKnowledgeBase",
            description = "Search the company knowledge base (policies, FAQs) and return the best "
                    + "answer with citations.")
    public String searchKnowledgeBase(
            @ToolParam(description = "The customer question about policies or products") String question) {
        metrics.toolCall("searchKnowledgeBase");
        if (question == null || question.isBlank()) {
            return "Please provide a question for the knowledge base.";
        }
        ChatResponse response = chatService.answer(question.trim(), null, tenantId);
        return response.answer();
    }

    private static String describe(OrderEntity order) {
        return "Order " + order.getOrderNumber() + ": status " + order.getStatus()
                + ", item " + order.getItemName()
                + ", total " + order.getTotalAmount().toPlainString() + " " + order.getCurrency()
                + ", customer " + order.getCustomerEmail()
                + ", placed " + order.getCreatedAt() + ".";
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
