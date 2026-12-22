package com.supportcopilot.agent;

/**
 * Small boundary around the LLM call with tools, so the agent logic can be tested without OpenAI.
 */
public interface SupportAgent {

    String chat(String systemPrompt, String userPrompt, SupportTools tools);
}
