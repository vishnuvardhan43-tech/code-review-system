package com.vishnu.code_review_assistant.ai.embedding;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface EmbeddingProvider {

    CompletableFuture<List<Float>> generateEmbedding(String text, String correlationId);

    boolean isAvailable();

    int getDimension();
}
