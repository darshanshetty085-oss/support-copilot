package com.supportcopilot.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class OpenAiAnswerGenerator implements AnswerGenerator {

    private static final String EMPTY_ANSWER = "I could not generate an answer. Please try again.";

    private final ChatClient chatClient;

    public OpenAiAnswerGenerator(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @Override
    public String generate(String systemPrompt, String userPrompt) {
        String answer = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();
        return answer == null || answer.isBlank() ? EMPTY_ANSWER : answer.trim();
    }
}
