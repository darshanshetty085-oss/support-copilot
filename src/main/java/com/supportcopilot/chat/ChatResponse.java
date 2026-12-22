package com.supportcopilot.chat;

import java.util.List;

public record ChatResponse(String answer, List<Source> sources, String conversationId) {

    /**
     * One retrieved chunk used to build the answer. The reference number matches the [n] citation
     * in the answer text.
     */
    public record Source(
            int reference,
            String documentId,
            String fileName,
            int chunkIndex,
            double score,
            String snippet) {
    }
}
