package com.supportcopilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunable RAG settings. Change these in application.yml instead of editing code.
 */
@ConfigurationProperties(prefix = "app.rag")
public class RagProperties {

    /** Target size of one chunk, in tokens. */
    private int chunkSize = 500;

    /** Number of tokens repeated between two neighbouring chunks. */
    private int chunkOverlap = 50;

    /** Minimum chunk size, in characters, before the splitter looks for a sentence break. */
    private int minChunkSizeChars = 100;

    /** Number of chunks retrieved from Qdrant for each question. */
    private int topK = 5;

    /** Minimum similarity score (0.0 to 1.0) for a chunk to be used as context. */
    private double similarityThreshold = 0.5;

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public int getChunkOverlap() {
        return chunkOverlap;
    }

    public void setChunkOverlap(int chunkOverlap) {
        this.chunkOverlap = chunkOverlap;
    }

    public int getMinChunkSizeChars() {
        return minChunkSizeChars;
    }

    public void setMinChunkSizeChars(int minChunkSizeChars) {
        this.minChunkSizeChars = minChunkSizeChars;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getSimilarityThreshold() {
        return similarityThreshold;
    }

    public void setSimilarityThreshold(double similarityThreshold) {
        this.similarityThreshold = similarityThreshold;
    }
}
