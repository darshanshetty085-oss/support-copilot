package com.supportcopilot.chat;

/**
 * Small boundary around the LLM call so the RAG logic can be tested without OpenAI.
 */
public interface AnswerGenerator {

    String generate(String systemPrompt, String userPrompt);
}
