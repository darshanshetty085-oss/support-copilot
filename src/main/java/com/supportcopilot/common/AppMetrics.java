package com.supportcopilot.common;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Custom application metrics, visible at /actuator/metrics.
 * Counters show how often each outcome happens; timers show how long retrieval and LLM calls take.
 */
@Component
public class AppMetrics {

    public static final String CHAT_REQUESTS = "support.copilot.chat.requests";
    public static final String CHAT_RETRIEVAL = "support.copilot.chat.retrieval";
    public static final String CHAT_GENERATION = "support.copilot.chat.generation";
    public static final String AGENT_REQUESTS = "support.copilot.agent.requests";
    public static final String AGENT_TOOL_CALLS = "support.copilot.agent.tool.calls";
    public static final String DOCUMENTS_INGESTED = "support.copilot.documents.ingested";
    public static final String REFUND_DECISIONS = "support.copilot.refunds.decisions";

    private final MeterRegistry registry;

    public AppMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    /** One chat question. Outcome is "answered", "no_answer" or "error". */
    public void chatRequest(String outcome) {
        count(CHAT_REQUESTS, "outcome", outcome);
    }

    /** One agent question. Outcome is "answered" or "error". */
    public void agentRequest(String outcome) {
        count(AGENT_REQUESTS, "outcome", outcome);
    }

    /** One tool call made by the agent, for example "getOrderStatus". */
    public void toolCall(String toolName) {
        count(AGENT_TOOL_CALLS, "tool", toolName);
    }

    /** One document upload. Outcome is "ready" or "failed". */
    public void documentIngested(String outcome) {
        count(DOCUMENTS_INGESTED, "outcome", outcome);
    }

    /** One human decision on a refund request: "approved" or "rejected". */
    public void refundDecision(String decision) {
        count(REFUND_DECISIONS, "decision", decision);
    }

    /** Runs a vector search and records how long it took. */
    public <T> T timeRetrieval(Supplier<T> action) {
        return Timer.builder(CHAT_RETRIEVAL).register(registry).record(action);
    }

    /** Runs an LLM call and records how long it took. */
    public <T> T timeGeneration(Supplier<T> action) {
        return Timer.builder(CHAT_GENERATION).register(registry).record(action);
    }

    private void count(String name, String tagName, String tagValue) {
        Counter.builder(name).tag(tagName, tagValue).register(registry).increment();
    }
}
