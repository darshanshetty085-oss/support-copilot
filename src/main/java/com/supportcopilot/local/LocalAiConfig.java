package com.supportcopilot.local;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Fake AI beans for the local profile. No OpenAI key and no Qdrant are needed.
 * The chat model returns fixed text. In agent chat it picks one real tool from keywords in
 * the question and includes the tool result in its answer. The vector store keeps chunks in
 * memory and uses simple word-hash embeddings.
 */
@Configuration
@Profile("local")
public class LocalAiConfig {

    @Bean
    public ChatModel localChatModel() {
        return new LocalChatModel();
    }

    @Bean
    public EmbeddingModel localEmbeddingModel() {
        return new LocalEmbeddingModel();
    }

    @Bean
    public VectorStore localVectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }
}
