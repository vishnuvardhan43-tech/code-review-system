package com.vishnu.code_review_assistant.ai.embedding;

import com.vishnu.code_review_assistant.client.OllamaClient;
import com.vishnu.code_review_assistant.config.OllamaProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
public class OllamaEmbeddingProvider implements EmbeddingProvider {

    private final OllamaClient ollamaClient;
    private final OllamaProperties ollamaProperties;

    public OllamaEmbeddingProvider(OllamaClient ollamaClient, OllamaProperties ollamaProperties) {
        this.ollamaClient = ollamaClient;
        this.ollamaProperties = ollamaProperties;
    }

    @Override
    public CompletableFuture<List<Float>> generateEmbedding(String text, String correlationId) {
        return ollamaClient.generateEmbedding(text, correlationId);
    }

    @Override
    public boolean isAvailable() {
        return ollamaClient.isHealthy();
    }

    @Override
    public int getDimension() {
        return ollamaProperties.getEmbeddingDimension();
    }
}
