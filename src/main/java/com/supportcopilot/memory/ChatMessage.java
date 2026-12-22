package com.supportcopilot.memory;

/**
 * One earlier message of a conversation. Role is either "USER" or "ASSISTANT".
 */
public record ChatMessage(String role, String content) {

    public static final String USER = "USER";
    public static final String ASSISTANT = "ASSISTANT";
}
