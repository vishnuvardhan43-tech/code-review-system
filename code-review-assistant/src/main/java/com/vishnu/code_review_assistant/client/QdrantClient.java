package com.vishnu.code_review_assistant.client;

import com.vishnu.code_review_assistant.config.QdrantProperties;
import com.vishnu.code_review_assistant.exception.QdrantException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * HTTP client for Qdrant vector database.
 * Handles vector similarity search and storage operations.
 */
@Slf4j
@Component
public class QdrantClient {
    
    private final WebClient qdrantWebClient;
    private final QdrantProperties qdrantProperties;

    public QdrantClient(WebClient qdrantWebClient, QdrantProperties qdrantProperties) {
        this.qdrantWebClient = qdrantWebClient;
        this.qdrantProperties = qdrantProperties;
    }

    /**
     * Search for similar vectors in Qdrant.
     * Used for RAG context enrichment before LLM analysis.
     * 
     * @param vector The embedding vector (typically 384 dims for all-MiniLM-L6-v2)
     * @param limit Number of results to return
     * @param correlationId For logging/tracing
     * @return CompletableFuture<List<SimilarResult>>
     */
    public CompletableFuture<List<SimilarResult>> searchSimilar(List<Float> vector, int limit, String correlationId) {
        if (!qdrantProperties.isEnabled()) {
            log.debug("[{}] Qdrant disabled - skipping similarity search", correlationId);
            return CompletableFuture.completedFuture(List.of());
        }

        log.debug("[{}] Qdrant similarity search - Limit: {}", correlationId, limit);

        try {
            // Build search request
            var requestBody = QdrantSearchRequestDTO.builder()
                    .vector(vector)
                    .limit(limit)
                    .threshold(qdrantProperties.getSimilarityThreshold())
                    .build();

            return qdrantWebClient.post()
                    .uri("/collections/{collectionName}/points/search", qdrantProperties.getCollectionName())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .onStatus(status -> !status.is2xxSuccessful(),
                            response -> reactor.core.publisher.Mono.error(
                                    new QdrantException(
                                            "Qdrant API error: " + response.statusCode(),
                                            qdrantProperties.isGracefulDegradation(),
                                            "SEARCH"
                                    )
                            ))
                    .bodyToMono(QdrantSearchResponseDTO.class)
                    .timeout(Duration.ofSeconds(qdrantProperties.getTimeoutSeconds()))
                    .toFuture()
                    .thenApply(response -> response != null ? response.getResult() : List.<SimilarResult>of())
                    .exceptionally(error -> {
                        if (qdrantProperties.isGracefulDegradation()) {
                            log.warn("[{}] Qdrant search failed, continuing without vectors: {}", correlationId, error.getMessage());
                            return List.<SimilarResult>of();
                        }
                        throw new QdrantException(error.getMessage(), error, false);
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing Qdrant search", correlationId, e);
            if (qdrantProperties.isGracefulDegradation()) {
                return CompletableFuture.completedFuture(List.of());
            }
            throw new QdrantException("Error preparing search: " + e.getMessage(), qdrantProperties.isGracefulDegradation(), "SEARCH");
        }
    }

    /**
     * Store vector in Qdrant.
     * Saves historical review patterns for future RAG.
     */
    public CompletableFuture<Boolean> storeVector(String id, List<Float> vector, String payload, String correlationId) {
        if (!qdrantProperties.isEnabled()) {
            log.debug("[{}] Qdrant disabled - skipping store", correlationId);
            return CompletableFuture.completedFuture(true);
        }

        log.debug("[{}] Qdrant store vector - Id: {}", correlationId, id);

        try {
            var requestBody = QdrantStoreRequestDTO.builder()
                    .id(id)
                    .vector(vector)
                    .payload(payload)
                    .build();

            return qdrantWebClient.put()
                    .uri("/collections/{collectionName}/points", qdrantProperties.getCollectionName())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(qdrantProperties.getTimeoutSeconds()))
                    .toFuture()
                    .thenApply(response -> true)
                    .exceptionally(error -> {
                        log.warn("[{}] Qdrant store failed: {}", correlationId, error.getMessage());
                        return qdrantProperties.isGracefulDegradation();
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing Qdrant store", correlationId, e);
            return CompletableFuture.completedFuture(qdrantProperties.isGracefulDegradation());
        }
    }

    /**
     * Health check for Qdrant.
     */
    public boolean isHealthy() {
        if (!qdrantProperties.isEnabled()) {
            return true;
        }
        try {
            return qdrantWebClient.get()
                    .uri("/")
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(5))
                    .toFuture()
                    .thenApply(response -> response.getStatusCode().is2xxSuccessful())
                    .get();
        } catch (Exception e) {
            log.warn("Qdrant health check failed: {}", e.getMessage());
            return qdrantProperties.isGracefulDegradation();
        }
    }

    // DTOs for Qdrant communication
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class QdrantSearchRequestDTO {
        private List<Float> vector;
        private int limit;
        private double threshold;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class QdrantSearchResponseDTO {
        private List<SimilarResult> result;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class SimilarResult {
        private String id;
        private double score;
        private Object payload;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class QdrantStoreRequestDTO {
        private String id;
        private List<Float> vector;
        private String payload;
    }
}
