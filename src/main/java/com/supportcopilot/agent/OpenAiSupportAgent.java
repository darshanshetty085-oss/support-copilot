package com.supportcopilot.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * Runs one agent turn. Spring AI sends the tool definitions to the model, runs the tools the
 * model asks for, sends the results back, and repeats until the model gives a final answer.
 */
@Component
public class OpenAiSupportAgent implements SupportAgent {

    private static final String EMPTY_ANSWER = "I could not generate an answer. Please try again.";

    private final ChatClient chatClient;

    public OpenAiSupportAgent(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @Override
    public String chat(String systemPrompt, String userPrompt, SupportTools tools) {
        String answer = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .tools(tools)
                .call()
                .content();
        return answer == null || answer.isBlank() ? EMPTY_ANSWER : answer.trim();
    }
}
