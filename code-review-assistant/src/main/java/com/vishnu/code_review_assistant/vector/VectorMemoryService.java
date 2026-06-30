package com.vishnu.code_review_assistant.vector;

import com.vishnu.code_review_assistant.ai.embedding.EmbeddingProvider;
import com.vishnu.code_review_assistant.client.QdrantClient;
import com.vishnu.code_review_assistant.config.QdrantProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class VectorMemoryService {

    private final EmbeddingProvider embeddingProvider;
    private final QdrantClient qdrantClient;
    private final QdrantProperties qdrantProperties;

    public VectorMemoryService(EmbeddingProvider embeddingProvider,
                               QdrantClient qdrantClient,
                               QdrantProperties qdrantProperties) {
        this.embeddingProvider = embeddingProvider;
        this.qdrantClient = qdrantClient;
        this.qdrantProperties = qdrantProperties;
    }

    public CompletableFuture<List<String>> searchSimilarPatterns(String codeContext, String correlationId) {
        long startTime = System.currentTimeMillis();

        if (!embeddingProvider.isAvailable() || !qdrantProperties.isEnabled()) {
            log.debug("[{}] Vector search skipped - provider unavailable or disabled", correlationId);
            return CompletableFuture.completedFuture(List.of());
        }

        return embeddingProvider.generateEmbedding(codeContext, correlationId)
                .thenCompose(vector -> {
                    log.debug("[{}] Embedding generated, searching Qdrant - Dimensions: {}",
                            correlationId, vector.size());
                    return qdrantClient.searchSimilar(vector,
                            qdrantProperties.getSimilaritySearchLimit(), correlationId);
                })
                .thenApply(results -> {
                    long duration = System.currentTimeMillis() - startTime;
                    List<String> patterns = results.stream()
                            .map(r -> {
                                String payload = r.getPayload() != null ? r.getPayload().toString() : "";
                                return "[similarity: " + String.format("%.2f", r.getScore()) + "] " + payload;
                            })
                            .toList();

                    log.info("[{}] Vector search complete - Results: {}, Duration: {}ms",
                            correlationId, patterns.size(), duration);
                    return patterns;
                })
                .exceptionally(error -> {
                    log.warn("[{}] Vector search failed, continuing without context: {}",
                            correlationId, error.getMessage());
                    return List.of();
                });
    }

    public CompletableFuture<Void> storeReviewVector(String taskId, String content, String correlationId) {
        long startTime = System.currentTimeMillis();

        if (!embeddingProvider.isAvailable() || !qdrantProperties.isEnabled()) {
            log.debug("[{}] Vector storage skipped - provider unavailable or disabled", correlationId);
            return CompletableFuture.completedFuture(null);
        }

        return embeddingProvider.generateEmbedding(content, correlationId)
                .thenCompose(vector -> {
                    log.debug("[{}] Embedding generated for storage, storing to Qdrant", correlationId);
                    return qdrantClient.storeVector(taskId, vector, content, correlationId);
                })
                .thenAccept(success -> {
                    long duration = System.currentTimeMillis() - startTime;
                    if (success) {
                        log.info("[{}] Review vector stored - TaskId: {}, Duration: {}ms",
                                correlationId, taskId, duration);
                    } else {
                        log.warn("[{}] Review vector storage failed - TaskId: {}", correlationId, taskId);
                    }
                })
                .exceptionally(error -> {
                    log.warn("[{}] Review vector storage error: {}", correlationId, error.getMessage());
                    return null;
                });
    }

    public boolean isAvailable() {
        return embeddingProvider.isAvailable() && qdrantProperties.isEnabled();
    }
}
