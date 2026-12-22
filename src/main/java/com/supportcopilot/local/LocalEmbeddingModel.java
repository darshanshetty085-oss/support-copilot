package com.supportcopilot.local;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Fake embedding model for the local profile. Each word is hashed into one slot of a
 * 1536 number vector, so texts with common words get a higher cosine similarity.
 * It makes no network call.
 */
public class LocalEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSIONS = 1536;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request.getInstructions();
        List<Embedding> embeddings = new ArrayList<>(inputs.size());
        for (int index = 0; index < inputs.size(); index++) {
            embeddings.add(new Embedding(toVector(inputs.get(index)), index));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return toVector(document.getText());
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private static float[] toVector(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }
        for (String word : text.toLowerCase(Locale.ROOT).split("\\W+")) {
            if (word.isEmpty()) {
                continue;
            }
            int slot = Math.floorMod(word.hashCode(), DIMENSIONS);
            vector[slot] += 1.0f;
        }
        double squaredLength = 0.0;
        for (float value : vector) {
            squaredLength += (double) value * value;
        }
        if (squaredLength > 0.0) {
            float length = (float) Math.sqrt(squaredLength);
            for (int index = 0; index < vector.length; index++) {
                vector[index] /= length;
            }
        }
        return vector;
    }
}
