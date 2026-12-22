package com.supportcopilot.local;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

/**
 * Fake chat model for the local profile. It makes no network call and the answer does not
 * come from a real language model.
 *
 * <p>For normal chat it returns a fixed text. For agent chat (when tools are present in the
 * prompt) it picks one tool from simple keywords in the question and asks Spring AI to run
 * it. When the tool result comes back, it returns a fixed answer that includes that result.
 */
public class LocalChatModel implements ChatModel {

    public static final String ANSWER =
            "Local profile is active. This is a fixed demo answer, not a real AI answer. [1]";

    public static final String TOOL_ANSWER_HEADER =
            "Local profile is active. This is a fixed demo answer built from a local tool call, "
                    + "not a real AI answer.";

    private static final Pattern ORDER_NUMBER = Pattern.compile("\\b([A-Za-z]{2,10}-\\d{1,10})\\b");

    /**
     * Spring AI adds the tools to the prompt only when the model options support tool calling.
     */
    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        List<Message> messages = prompt.getInstructions();
        if (!messages.isEmpty() && messages.get(messages.size() - 1) instanceof ToolResponseMessage toolResponse) {
            return textResponse(toolResultAnswer(toolResponse));
        }
        if (!hasTools(prompt)) {
            return textResponse(ANSWER);
        }
        Message last = messages.isEmpty() ? null : messages.get(messages.size() - 1);
        String question = last instanceof UserMessage ? extractQuestion(last.getText()) : "";
        return agentResponse(question);
    }

    private static boolean hasTools(Prompt prompt) {
        return prompt.getOptions() instanceof ToolCallingChatOptions options
                && options.getToolCallbacks() != null
                && !options.getToolCallbacks().isEmpty();
    }

    private static ChatResponse agentResponse(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        String orderNumber = findOrderNumber(question);

        if (lower.contains("ticket")
                || lower.contains("human agent")
                || lower.contains("talk to a human")
                || lower.contains("speak to a human")) {
            String subject = question.length() > 80 ? question.substring(0, 80) : question;
            if (subject.isBlank()) {
                subject = "Support request";
            }
            String priority = lower.contains("high") || lower.contains("urgent") ? "HIGH"
                    : lower.contains("low") ? "LOW" : "MEDIUM";
            return toolCallResponse("createTicket",
                    "{\"subject\":" + json(subject)
                            + ",\"description\":" + json(question)
                            + ",\"priority\":" + json(priority) + "}");
        }

        if (lower.contains("refund")) {
            if (orderNumber == null) {
                return textResponse("Local profile: please include an order number, for example "
                        + "\"Request a refund for ORD-1001 because it arrived damaged\".");
            }
            return toolCallResponse("requestRefund",
                    "{\"orderNumber\":" + json(orderNumber)
                            + ",\"reason\":" + json(question) + "}");
        }

        if (orderNumber != null || lower.contains("order status") || lower.contains("check order")
                || lower.contains("track my order")) {
            if (orderNumber == null) {
                return textResponse("Local profile: please include an order number, for example "
                        + "\"Check order ORD-1001\".");
            }
            return toolCallResponse("getOrderStatus", "{\"orderNumber\":" + json(orderNumber) + "}");
        }

        if (lower.contains("policy") || lower.contains("return") || lower.contains("how long")
                || lower.contains("faq") || lower.contains("knowledge") || lower.contains("shipping")
                || lower.contains("warranty") || lower.contains("damaged")) {
            return toolCallResponse("searchKnowledgeBase", "{\"question\":" + json(question) + "}");
        }

        return textResponse(ANSWER + "\n\nTry: \"Check order ORD-1001\", "
                + "\"Request a refund for ORD-1001 because it arrived damaged\", or "
                + "\"Create a ticket: my order ORD-1001 arrived damaged\".");
    }

    private static String extractQuestion(String text) {
        if (text == null) {
            return "";
        }
        int marker = text.lastIndexOf("Customer question:");
        if (marker >= 0) {
            return text.substring(marker + "Customer question:".length()).trim();
        }
        return text.trim();
    }

    private static String findOrderNumber(String question) {
        Matcher matcher = ORDER_NUMBER.matcher(question);
        return matcher.find() ? matcher.group(1).toUpperCase(Locale.ROOT) : null;
    }

    private static String toolResultAnswer(ToolResponseMessage toolResponse) {
        StringBuilder result = new StringBuilder(TOOL_ANSWER_HEADER);
        for (ToolResponseMessage.ToolResponse response : toolResponse.getResponses()) {
            result.append("\n\n").append(response.name()).append(": ").append(response.responseData());
        }
        return result.toString();
    }

    private static ChatResponse textResponse(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private static ChatResponse toolCallResponse(String name, String argumentsJson) {
        AssistantMessage.ToolCall call = new AssistantMessage.ToolCall(
                "local-" + UUID.randomUUID(), "function", name, argumentsJson);
        AssistantMessage message = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(call))
                .build();
        return new ChatResponse(List.of(new Generation(message)));
    }

    private static String json(String value) {
        String text = value == null ? "" : value;
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return out.append('"').toString();
    }
}
